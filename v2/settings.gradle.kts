// GazePlay v2 — standalone Gradle build (ADR-0009). Run every command from this directory.

pluginManagement {
    includeBuild("build-logic")
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

plugins {
    // Downloads the Java toolchain declared in gradle/libs.versions.toml when it is not installed.
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

dependencyResolutionManagement {
    // Repositories are declared here only: a module cannot add its own (supply-chain control).
    repositoriesMode = RepositoriesMode.FAIL_ON_PROJECT_REPOS
    repositories {
        mavenCentral()
        // jitpack serves only the legacy Tobii JNI bridge, and that artifact can come from nowhere else.
        exclusiveContent {
            forRepository {
                maven("https://jitpack.io") { name = "jitpack" }
            }
            filter {
                includeModule("com.github.GazePlay", "TobiiStreamEngineForJava")
            }
        }
    }
}

rootProject.name = "gazeplay"

include(":platform:gaze-api")
include(":platform:gaze-tobii")
include(":platform:gaze-mouse")
include(":platform:sdk")
include(":platform:sdk-processor")
include(":platform:sdk-testkit")
include(":platform:core")
include(":platform:legacy-bridge")
include(":app")

// Every directory of games/ that contains a build file is a game module: adding a game never
// requires editing this file (ADR-0004).
file("games").listFiles()
    ?.filter { it.isDirectory && it.resolve("build.gradle.kts").isFile }
    ?.sortedBy { it.name }
    ?.forEach { include(":games:${it.name}") }
