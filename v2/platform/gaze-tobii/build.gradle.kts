// Tobii Stream Engine source (Windows x64, Linux x64). Backend "jni": the legacy bridge used by v1,
// kept as the default until the FFM backend is validated on real hardware (ADR-0003).
plugins {
    id("gazeplay.java-conventions")
}

dependencies {
    api(project(":platform:gaze-api"))
    implementation(libs.tobii.jni)
    implementation(libs.slf4j.api)

    testImplementation(testFixtures(project(":platform:gaze-api")))
}
