// GazePlay v2 application: entry point, menu, game launcher. Games are discovered at run time.
plugins {
    id("gazeplay.javafx-conventions")
    id("gazeplay.packaging")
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

// Installers (ADR-0006): see build-logic/src/main/kotlin/gazeplay.packaging.gradle.kts.
gazeplayPackaging {
    appName = "GazePlay"
    appVersion = providers.gradleProperty("gazeplayVersion")
    vendor = "GazePlay"
    appDescription = "Eye-tracking games"
    mainClass = application.mainClass
    // Measured with jdeps --print-module-deps on the packaged jars (2026-12-11): java.desktop (javax.imageio,
    // also required by javafx.base), java.logging and java.naming (logback). java.xml comes with java.desktop,
    // jdk.unsupported with javafx.graphics. jdk.localedata: month names and number formats of the GazePlay
    // languages (MessageFormat, DateTimeFormatter), reduced to those languages by `locales`. java.net.http
    // (2026-12-12, ADR-0017): the pictures of "Let's sing" (HttpThumbnailFetcher); TLS is in java.base since JDK 22.
    // jdk.httpserver: its player page, served on 127.0.0.1 only (LocalPlayerServer).
    // checkRuntimeModules fails the packaging when jdeps finds a module missing here.
    jdkModules = listOf("java.base", "java.desktop", "java.logging", "java.naming", "java.net.http", "jdk.httpserver",
        "jdk.localedata")
    javafxModules = listOf("javafx.base", "javafx.graphics", "javafx.controls", "javafx.media")
    // The 21 languages of GazePlay (v1 translations).
    locales = listOf("en", "ar", "be", "de", "el", "es", "fi", "fr", "hi", "hr", "id", "it", "ja", "ms", "nl", "pl",
        "pt", "ru", "sq", "vi", "zh")
    javaOptions = listOf(
        // The Tobii JNI bridge (class path) and JavaFX (modules of the runtime image) load native code.
        "--enable-native-access=ALL-UNNAMED,javafx.graphics,javafx.media",
    )
    // Never change it: Windows recognises the installed GazePlay 2 by this identifier to upgrade it.
    windowsUpgradeUuid = "ff45c4a8-d227-4394-9c59-51b86ff5ec00"
}
