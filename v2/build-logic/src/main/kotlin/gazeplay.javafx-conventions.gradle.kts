// Java module that uses JavaFX.

plugins {
    id("gazeplay.java-conventions")
    id("org.openjfx.javafxplugin")
}

val libs = the<VersionCatalogsExtension>().named("libs")

javafx {
    version = libs.findVersion("javafx").get().requiredVersion
    modules("javafx.base", "javafx.graphics", "javafx.controls", "javafx.media")
}
