import com.vanniktech.maven.publish.JavaLibrary
import com.vanniktech.maven.publish.JavadocJar
import com.vanniktech.maven.publish.SourcesJar
import de.undercouch.gradle.tasks.download.Download
import org.gradle.internal.extensions.stdlib.capitalized

plugins {
    `java-library`
    alias(libs.plugins.gradleDownloadTask)
    alias(libs.plugins.mavenPublish)
}

// hidapi version built from the `hidapi` submodule; it is part of the built library file names.
val HIDAPI_VERSION = "0.15.0"

// Where the natives come from:
// - CI passes -Phidapi4k.nativesDir=<dir>, holding the libraries built earlier in the same workflow run
//   as <dir>/natives-<os>-<arch>/<library file>.
// - Otherwise (local builds) they are downloaded from a natives GitHub release.
val nativesDir: String? = providers.gradleProperty("hidapi4k.nativesDir").orNull
val nativesRelease: String = providers.gradleProperty("hidapi4k.nativesRelease").getOrElse("natives-0.15.11")
val RELEASE_URL = "https://github.com/nathanieloliveira/hidapi4k/releases/download/$nativesRelease"

data class PlatformNative(
    val os: String,
    val architecture: String,
    /** Zip to download when building locally. */
    val download: String,
    /** Library path inside the zip, or file name inside the CI artifact folder. */
    val sourceName: String,
    val targetName: String,
    /** Always downloaded (not built by CI): the official libusb/hidapi Windows x64 build. */
    val official: Boolean = false,
)

val downloads = listOf(
    PlatformNative("linux", "x86_64", "$RELEASE_URL/hidapi-ubuntu-24.04.so.zip", "libhidapi-hidraw.so.$HIDAPI_VERSION", "libhidapi.so"),
    PlatformNative("linux", "aarch64", "$RELEASE_URL/hidapi-ubuntu-24.04-arm.so.zip", "libhidapi-hidraw.so.$HIDAPI_VERSION", "libhidapi.so"),
    PlatformNative(
        "windows", "x86_64",
        "https://github.com/libusb/hidapi/releases/download/hidapi-$HIDAPI_VERSION/hidapi-win.zip",
        "x64/hidapi.dll", "hidapi.dll",
        official = true,
    ),
    PlatformNative("windows", "aarch64", "$RELEASE_URL/hidapi-windows-11-arm.dll.zip", "hidapi.dll", "hidapi.dll"),
    PlatformNative("macos", "x86_64", "$RELEASE_URL/hidapi-macos-x86_64.dylib.zip", "libhidapi.$HIDAPI_VERSION.dylib", "libhidapi.dylib"),
    PlatformNative("macos", "aarch64", "$RELEASE_URL/hidapi-macos-latest.dylib.zip", "libhidapi.$HIDAPI_VERSION.dylib", "libhidapi.dylib"),
)

// hidapi's own license, shipped with the binaries we redistribute (hidapi is used under its BSD option).
val hidapiLicense = rootProject.file("hidapi/LICENSE-bsd.txt")

val copyTasks = downloads.map { plat ->
    val suffix = "${plat.os.capitalized()}${plat.architecture.capitalized()}"

    val source: Any = if (nativesDir != null && !plat.official) {
        rootProject.file(nativesDir).resolve("natives-${plat.os}-${plat.architecture}/${plat.sourceName}")
    } else {
        val downloadTask = tasks.register<Download>("download$suffix") {
            src(plat.download)
            dest(layout.buildDirectory.dir("downloads/zip/$suffix"))
            onlyIfModified(true)
        }
        val unzipTask = tasks.register<Copy>("unzip$suffix") {
            from(downloadTask.map { zipTree(it.outputs.files.singleFile) })
            into(layout.buildDirectory.dir("downloads/$suffix"))
        }
        unzipTask.map { it.destinationDir.resolve(plat.sourceName) }
    }

    val copyTask = tasks.register<Copy>("copy$suffix") {
        from(source)
        into(layout.buildDirectory.dir("natives/$suffix"))
        rename { plat.targetName }
    }

    // Single-platform jar, published with classifier <os>-<arch> (e.g. linux-x86_64).
    val jarTask = tasks.register<Jar>("jar$suffix") {
        archiveClassifier.set("${plat.os}-${plat.architecture}")
        from(copyTask) { into("hidapi4k/${plat.os}/${plat.architecture}") }
        from(hidapiLicense) { into("META-INF"); rename { "LICENSE-hidapi.txt" } }
    }
    tasks.named("assemble") { dependsOn(jarTask) }
    publishing.publications.withType<MavenPublication>().configureEach { artifact(jarTask) }

    plat to copyTask
}

// The main (unclassified) jar holds every platform: Loader.kt resolves hidapi4k/{os}/{arch}/{lib}.
tasks.jar {
    copyTasks.forEach { (plat, copyTask) ->
        from(copyTask) { into("hidapi4k/${plat.os}/${plat.architecture}") }
    }
    from(hidapiLicense) { into("META-INF"); rename { "LICENSE-hidapi.txt" } }
}

mavenPublishing {
    configure(JavaLibrary(javadocJar = JavadocJar.Empty(), sourcesJar = SourcesJar.Empty()))
    pom {
        name.set("hidapi4k natives")
        description.set("Prebuilt libusb/hidapi native libraries for hidapi4k (Windows, Linux and macOS; x86_64 and aarch64).")
    }
}
