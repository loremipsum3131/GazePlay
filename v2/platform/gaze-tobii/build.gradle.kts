// Tobii Stream Engine source (Windows x64, Linux x64). Backend "jni": the legacy bridge used by v1,
// kept as the default until the FFM backend is validated on real hardware (ADR-0003). Backend "ffm":
// Stream Engine called directly (Foreign Function and Memory API); its binary is taken from the JNI jar.
plugins {
    id("gazeplay.java-conventions")
}

dependencies {
    api(project(":platform:gaze-api"))
    implementation(libs.tobii.jni)
    implementation(libs.slf4j.api)

    testImplementation(testFixtures(project(":platform:gaze-api")))
}

tasks.withType<Test>().configureEach {
    // The tests load the real Stream Engine (System.load for JNI, SymbolLookup for FFM), as the application
    // does with the same flag (app/build.gradle.kts).
    jvmArgs("--enable-native-access=ALL-UNNAMED")
}
