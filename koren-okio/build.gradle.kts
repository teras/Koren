val okioV = "3.16.0"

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
    mingwX64()

    sourceSets {
        val commonMain by getting {
            dependencies {
                api(project(":koren"))
                implementation("com.squareup.okio:okio:$okioV")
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