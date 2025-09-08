plugins {
    kotlin("multiplatform") version "2.2.10" apply false
}

group = "onl.ycode"
version = "0.1.0"

subprojects {
    group = rootProject.group
    version = rootProject.version

    repositories {
        mavenCentral()
        mavenLocal()
    }
}

tasks.register("publishAllToMavenLocal") {
    group = "publishing"
    description = "Publish all modules to Maven local"
    dependsOn(subprojects.map { "${it.path}:publishToMavenLocal" })
}