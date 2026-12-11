// A GazePlay game module: games/<id>/ with only `plugins { id("gazeplay.game") }` in its build file.
// The directory name is the game id (checked by the SDK annotation processor).

plugins {
    id("gazeplay.javafx-conventions")
}

val gameId = project.name

dependencies {
    // A game sees the SDK only (ARCHITECTURE §3).
    "implementation"(project(":platform:sdk"))
    "annotationProcessor"(project(":platform:sdk-processor"))
    "testImplementation"(project(":platform:sdk-testkit"))
}

tasks.withType<JavaCompile>().configureEach {
    options.compilerArgs.add("-Agazeplay.gameId=$gameId")
}

// Mandatory resources of each game of the module (see VerifyGameResources).
val mainClassesDirectory = the<SourceSetContainer>()["main"].java.destinationDirectory
val verifyGameResources = tasks.register<VerifyGameResources>("verifyGameResources") {
    description = "Checks the mandatory resources of the games of this module."
    group = "verification"
    classesDirectory = mainClassesDirectory
    val resources = layout.projectDirectory.dir("src/main/resources")
    if (resources.asFile.isDirectory) {
        resourcesDirectory = resources
    }
    marker = layout.buildDirectory.file("verify-game-resources/ok")
    dependsOn(tasks.named("compileJava"))
}

// A game sees the SDK only (ARCHITECTURE §3): any other project dependency fails the build.
val allowedProjects = setOf(":platform:sdk", ":platform:sdk-processor", ":platform:sdk-testkit")
configurations.configureEach {
    withDependencies {
        filterIsInstance<ProjectDependency>()
            .filter { it.path !in allowedProjects }
            .forEach { throw GradleException("Game module $gameId may only depend on the SDK, not on ${it.path} (ARCHITECTURE §3)") }
    }
}

tasks.named("check") {
    dependsOn(verifyGameResources)
}
