import com.vanniktech.maven.publish.MavenPublishBaseExtension

plugins {
    // this is necessary to avoid the plugins to be loaded multiple times
    // in each subproject's classloader
    alias(libs.plugins.composeHotReload) apply false
    alias(libs.plugins.composeMultiplatform) apply false
    alias(libs.plugins.composeCompiler) apply false
    alias(libs.plugins.kotlinMultiplatform) apply false
    alias(libs.plugins.gradleDownloadTask) apply false
    alias(libs.plugins.mavenPublish) apply false
}

// Shared Maven Central settings for every published module (hidapi-ffm, hidapi-natives).
// Credentials and the signing key come from Gradle properties, set as ORG_GRADLE_PROJECT_* env vars in CI:
// mavenCentralUsername, mavenCentralPassword, signingInMemoryKey, signingInMemoryKeyId, signingInMemoryKeyPassword.
subprojects {
    plugins.withId("com.vanniktech.maven.publish") {
        extensions.configure<MavenPublishBaseExtension> {
            publishToMavenCentral(automaticRelease = true)
            if (providers.gradleProperty("signingInMemoryKey").isPresent || providers.gradleProperty("signing.keyId").isPresent) {
                signAllPublications()
            }
            pom {
                url.set("https://github.com/nathanieloliveira/hidapi4k")
                inceptionYear.set("2026")
                licenses {
                    license {
                        name.set("The Apache License, Version 2.0")
                        url.set("https://www.apache.org/licenses/LICENSE-2.0.txt")
                        distribution.set("repo")
                    }
                }
                developers {
                    developer {
                        id.set("nathanieloliveira")
                        name.set("Nathaniel Salvador de Oliveira")
                        url.set("https://github.com/nathanieloliveira")
                    }
                }
                scm {
                    url.set("https://github.com/nathanieloliveira/hidapi4k")
                    connection.set("scm:git:git://github.com/nathanieloliveira/hidapi4k.git")
                    developerConnection.set("scm:git:ssh://git@github.com/nathanieloliveira/hidapi4k.git")
                }
            }
        }
    }
}
