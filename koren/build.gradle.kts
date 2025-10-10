plugins {
    kotlin("multiplatform")
    `maven-publish`
}

kotlin {
    applyDefaultHierarchyTemplate()

    jvmToolchain(11)

    jvm()
    linuxX64()
    linuxArm64()
    macosX64()
    macosArm64()
    mingwX64()

    sourceSets {
        val commonMain by getting {
            dependencies {
                // No dependencies for core module
            }
        }
        val nativeMain by getting

        val posixMain by creating {
            dependsOn(nativeMain)
        }

        val linuxMain by getting {
            dependsOn(posixMain)
        }

        val jvmMain by getting

    }
}