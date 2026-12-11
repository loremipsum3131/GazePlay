// Gaze model, source SPI, dispatching and fixation detection. Pure Java: no UI toolkit dependency,
// so every GAZE-COMPAT invariant can be unit-tested (docs/refonte/GAZE-COMPAT.md).
plugins {
    id("gazeplay.java-conventions")
    `java-test-fixtures`
}

dependencies {
    // GazeSourceContract: the test suite every GazeSource implementation must pass.
    testFixturesImplementation(platform(libs.junit.bom))
    testFixturesImplementation(libs.junit.jupiter)
    testFixturesImplementation(libs.assertj.core)
}
