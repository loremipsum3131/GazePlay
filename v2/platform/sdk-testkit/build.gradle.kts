// Test helpers for games and platform UI code: JavaFX toolkit bootstrap, scripted gaze, GameHarness.
plugins {
    id("gazeplay.javafx-conventions")
}

dependencies {
    api(project(":platform:core"))
    api(project(":platform:sdk"))
    implementation(platform(libs.junit.bom))
    implementation(libs.junit.jupiter)
}
