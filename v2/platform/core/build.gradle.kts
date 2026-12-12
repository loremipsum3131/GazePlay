// Implementations behind the game SDK: settings (read from the v1 files), translations, game catalog,
// game sessions, JavaFX gaze service.
plugins {
    id("gazeplay.javafx-conventions")
}

dependencies {
    api(project(":platform:sdk"))
    api(project(":platform:gaze-mouse"))
    implementation(project(":platform:gaze-tobii"))
    implementation(libs.slf4j.api)

    testImplementation(project(":platform:sdk-testkit"))
    // Logs captured by the tests that check no personal path is logged.
    testImplementation(libs.logback.classic)
    testAnnotationProcessor(project(":platform:sdk-processor"))
}
