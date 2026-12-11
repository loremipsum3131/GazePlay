// Annotation processor of the game SDK: registers @GazePlayGame classes (META-INF/services) and
// rejects invalid declarations at compile time. No dependency: it refers to the SDK by class names.
plugins {
    id("gazeplay.java-conventions")
}

dependencies {
    testImplementation(project(":platform:sdk"))
}
