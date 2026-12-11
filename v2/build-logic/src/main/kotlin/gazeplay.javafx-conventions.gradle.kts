// Java module that uses JavaFX.
//
// JavaFX 25 has no headless platform: tests that need the toolkit are tagged @Tag("fx") and run by the
// fxTest task (part of check), which needs a display — xvfb-run on Linux CI, a real or nested
// display (e.g. Xephyr) locally. Plain unit tests stay in the test task and need no display.
// Tests that move the real pointer (JavaFX Robot) are also tagged "pointer": they depend on the display
// server's pointer behaviour, so they are excluded from check and run on demand by fxPointerTest
// (never on a developer's desktop display: the pointer would move).

plugins {
    id("gazeplay.java-conventions")
    id("org.openjfx.javafxplugin")
}

val libs = the<VersionCatalogsExtension>().named("libs")

javafx {
    version = libs.findVersion("javafx").get().requiredVersion
    modules("javafx.base", "javafx.graphics", "javafx.controls", "javafx.media")
}

tasks.named<Test>("test") {
    useJUnitPlatform {
        excludeTags("fx")
    }
}

val testSourceSet = the<SourceSetContainer>()["test"]

// One JavaFX test task at a time on the shared display (see FxDisplay).
val fxDisplay = gradle.sharedServices.registerIfAbsent("fxDisplay", FxDisplay::class) {
    maxParallelUsages = 1
}

val fxTest = tasks.register<Test>("fxTest") {
    description = "Runs the tests tagged fx (JavaFX toolkit required: needs a display)."
    group = "verification"
    testClassesDirs = testSourceSet.output.classesDirs
    classpath = testSourceSet.runtimeClasspath
    useJUnitPlatform {
        includeTags("fx")
        excludeTags("pointer")
    }
    // Software rendering: works on CI machines without GPU.
    systemProperty("prism.order", "sw")
    usesService(fxDisplay)
    shouldRunAfter(tasks.named("test"))
}

tasks.register<Test>("fxPointerTest") {
    description = "Runs the tests that move the real pointer (tag pointer). Use a nested or virtual display."
    group = "verification"
    testClassesDirs = testSourceSet.output.classesDirs
    classpath = testSourceSet.runtimeClasspath
    useJUnitPlatform {
        includeTags("pointer")
    }
    systemProperty("prism.order", "sw")
    usesService(fxDisplay)
}

tasks.named("check") {
    dependsOn(fxTest)
}
