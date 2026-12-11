// Public API of GazePlay games: the only module a game may depend on (ARCHITECTURE §3, GAME-SDK.md).
plugins {
    id("gazeplay.javafx-conventions")
}

dependencies {
    api(project(":platform:gaze-api"))
}
