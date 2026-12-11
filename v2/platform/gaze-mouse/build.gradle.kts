// Mouse (and any software driving the cursor) as a gaze source, on every platform.
plugins {
    id("gazeplay.java-conventions")
}

dependencies {
    api(project(":platform:gaze-api"))
    testImplementation(testFixtures(project(":platform:gaze-api")))
}
