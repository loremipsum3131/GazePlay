import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property

/** Settings of the gazeplay.packaging convention, given by the application module (app/build.gradle.kts). */
interface GazePlayPackagingExtension {
    /** Name of the application, of its launcher and of the installers. */
    val appName: Property<String>

    /** Numeric version (jpackage: up to three numbers, the first one at least 1 on macOS). */
    val appVersion: Property<String>

    val vendor: Property<String>

    val appDescription: Property<String>

    val mainClass: Property<String>

    /** JDK modules of the runtime image, measured with jdeps (checked by checkRuntimeModules). */
    val jdkModules: ListProperty<String>

    /** JavaFX modules of the runtime image, linked from the OpenJFX jmods. */
    val javafxModules: ListProperty<String>

    /** Locales kept in jdk.localedata: the languages of GazePlay. */
    val locales: ListProperty<String>

    /** Options of the Java runtime, written in the launcher configuration. */
    val javaOptions: ListProperty<String>

    /** Windows: identifies the product across versions, so that an installer upgrades the previous one. */
    val windowsUpgradeUuid: Property<String>
}
