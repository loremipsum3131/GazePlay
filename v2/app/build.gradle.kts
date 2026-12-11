// GazePlay v2 application: entry point, menu, game launcher. Games are discovered at run time.
plugins {
    id("gazeplay.javafx-conventions")
    application
}

dependencies {
    implementation(project(":platform:core"))
    implementation(project(":platform:legacy-bridge"))
    implementation(libs.picocli)
    implementation(libs.slf4j.api)
    runtimeOnly(libs.logback.classic)

    testImplementation(project(":platform:sdk-testkit"))
}

// Every game module is on the runtime class path: adding a game never requires editing this file.
// Same rule as settings.gradle.kts: a directory of games/ with a build file is a game module.
val gameModules = rootDir.resolve("games").listFiles()
    ?.filter { it.isDirectory && it.resolve("build.gradle.kts").isFile }
    ?.map { ":games:${it.name}" }
    .orEmpty()
dependencies {
    gameModules.forEach { runtimeOnly(project(it)) }
}

application {
    mainClass = "net.gazeplay.app.Launcher"
    applicationDefaultJvmArgs = listOf(
        // The Tobii JNI bridge loads native code (System.load): allowed explicitly (Java 25 warns otherwise).
        "--enable-native-access=ALL-UNNAMED",
    )
}

tasks.named<JavaExec>("run") {
    // The openjfx plugin reconfigures the run task at execution time (Task.extensions): Gradle then runs
    // this task without the configuration cache instead of failing.
    notCompatibleWithConfigurationCache("org.openjfx.javafxplugin 0.1.0 reads Task.extensions at execution time")
    // Lets `./gradlew :app:run --args="..."` reach the application; user.home can be redirected with
    // -PgazeplayHome=<dir> to never touch the real ~/GazePlay during development.
    providers.gradleProperty("gazeplayHome").orNull?.let { systemProperty("user.home", it) }
    // GazePlay 1.x distribution running the games not ported yet (ADR-0010): -PlegacyHome=<dir>.
    providers.gradleProperty("legacyHome").orNull?.let { systemProperty("gazeplay.legacy.home", it) }
    // Java 17 runtime for a 1.x distribution built without lib/jre (development only): -PlegacyJava=<java>.
    providers.gradleProperty("legacyJava").orNull?.let { systemProperty("gazeplay.legacy.java", it) }
}
