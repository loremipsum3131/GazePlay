// Temporary bridge (ADR-0010): lists the v1 games not yet ported and starts them with the installed v1
// distribution, in its own process, exactly as v1 started each game. No v1 code or dependency here.
plugins {
    id("gazeplay.javafx-conventions")
}

dependencies {
    api(project(":platform:sdk"))
    implementation(libs.slf4j.api)
}
