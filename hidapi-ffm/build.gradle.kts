plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.mavenPublish)
}

kotlin {
    jvmToolchain {
        languageVersion = JavaLanguageVersion.of(25)
        vendor = JvmVendorSpec.ADOPTIUM
    }
    jvm {

    }
    
    sourceSets {
        commonMain.dependencies {

        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
        }
        jvmMain.dependencies {
            implementation(libs.jna.core)
            // All-platform natives jar; exclude it and add a classifier jar to ship a single platform.
            runtimeOnly(project(":hidapi-natives"))
        }
    }
}

mavenPublishing {
    pom {
        name.set("hidapi4k FFM")
        description.set("JVM 25 FFM (java.lang.foreign) bindings for libusb/hidapi, written in Kotlin.")
    }
}
