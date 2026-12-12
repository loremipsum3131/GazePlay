import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.FileSystemOperations
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Classpath
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.process.ExecOperations
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import java.util.HexFormat
import javax.inject.Inject

// Tasks of the gazeplay.packaging convention (ADR-0006): jlink runtime, jpackage image and installers.
// Every JDK tool comes from the Java toolchain of the build (javaHome), never from the PATH.

/** A JDK tool of the toolchain at {@code javaHome}. */
internal fun jdkTool(javaHome: File, name: String, platform: PackagingPlatform): String =
    javaHome.resolve("bin").resolve(name + platform.exe).absolutePath

/** SHA-256 of a file, lowercase hex. */
internal fun sha256(file: Path): String {
    val digest = MessageDigest.getInstance("SHA-256")
    Files.newInputStream(file).use { input ->
        val buffer = ByteArray(1 shl 16)
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            digest.update(buffer, 0, read)
        }
    }
    return HexFormat.of().formatHex(digest.digest())
}

/**
 * Fails when jdeps finds that the packaged jars need a module the runtime image does not contain: the list
 * of modules is measured once (jdeps), written in the build file, and checked on every packaging.
 */
abstract class CheckRuntimeModules : DefaultTask() {

    @get:Internal
    abstract val javaHome: DirectoryProperty

    /** Version of the toolchain (input: a new JDK may change the result). */
    @get:Input
    abstract val javaVersion: Property<String>

    /** Packaged jars, JavaFX excluded. */
    @get:Classpath
    abstract val jars: ConfigurableFileCollection

    /** JavaFX modular jars, to resolve the JavaFX modules the jars use. */
    @get:Classpath
    abstract val javafxJars: ConfigurableFileCollection

    /** Modules of the runtime image. */
    @get:Input
    abstract val modules: ListProperty<String>

    @get:Input
    abstract val platform: Property<PackagingPlatform>

    @get:OutputFile
    abstract val report: RegularFileProperty

    @get:Inject
    abstract val exec: ExecOperations

    @TaskAction
    fun check() {
        val output = ByteArrayOutputStream()
        val release = javaVersion.get().substringBefore('.')
        exec.exec {
            executable = jdkTool(javaHome.get().asFile, "jdeps", platform.get())
            args("--multi-release", release, "--ignore-missing-deps", "--print-module-deps",
                "--module-path", javafxJars.files.joinToString(File.pathSeparator))
            args(jars.files.map { it.absolutePath })
            standardOutput = output
        }
        val needed = output.toString().trim().lines().last().split(',').map { it.trim() }.filter { it.isNotEmpty() }
        val missing = needed - modules.get().toSet()
        if (missing.isNotEmpty()) {
            throw GradleException("jdeps: the packaged jars need $missing, missing from the runtime image " +
                "(gazeplayPackaging.jdkModules). jdeps reports: ${needed.joinToString(",")}")
        }
        report.get().asFile.writeText("jdeps --print-module-deps: ${needed.joinToString(",")}\n" +
            "runtime image: ${modules.get().joinToString(",")}\n")
    }
}

/** Minimal Java runtime of the application: the JDK modules jdeps found, plus the JavaFX jmods. */
abstract class JLinkRuntime : DefaultTask() {

    @get:Internal
    abstract val javaHome: DirectoryProperty

    @get:Input
    abstract val javaVersion: Property<String>

    /** OpenJFX jmods of the same version as the JavaFX jars. */
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val javafxJmods: DirectoryProperty

    @get:Input
    abstract val modules: ListProperty<String>

    /** Locales kept by jdk.localedata (the GazePlay languages). */
    @get:Input
    abstract val locales: ListProperty<String>

    @get:Input
    abstract val platform: Property<PackagingPlatform>

    @get:OutputDirectory
    abstract val runtime: DirectoryProperty

    @get:Inject
    abstract val exec: ExecOperations

    @get:Inject
    abstract val fs: FileSystemOperations

    @TaskAction
    fun link() {
        val output = runtime.get().asFile
        fs.delete { delete(output) }
        val home = javaHome.get().asFile
        // A JDK without jmods/ links from its own run-time image (JEP 493, Temurin 25).
        val modulePath = listOfNotNull(javafxJmods.get().asFile, home.resolve("jmods").takeIf { it.isDirectory })
        exec.exec {
            executable = jdkTool(home, "jlink", platform.get())
            args("--module-path", modulePath.joinToString(File.pathSeparator))
            args("--add-modules", modules.get().joinToString(","))
            if (locales.get().isNotEmpty()) {
                args("--include-locales=" + locales.get().joinToString(","))
            }
            // No bin/java: the application is started by the jpackage launcher only.
            args("--strip-debug", "--no-header-files", "--no-man-pages", "--strip-native-commands")
            args("--compress=zip-6")
            args("--output", output.absolutePath)
        }
    }
}

/** The application image (jpackage --type app-image). */
abstract class JPackageImage : DefaultTask() {

    @get:Internal
    abstract val javaHome: DirectoryProperty

    @get:Input
    abstract val javaVersion: Property<String>

    @get:Input
    abstract val platform: Property<PackagingPlatform>

    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val runtime: DirectoryProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NAME_ONLY)
    abstract val mainJar: RegularFileProperty

    /** Every other jar of the class path. */
    @get:Classpath
    abstract val classPath: ConfigurableFileCollection

    @get:Input
    abstract val mainClass: Property<String>

    @get:Input
    abstract val appName: Property<String>

    @get:Input
    abstract val appVersion: Property<String>

    @get:Input
    abstract val vendor: Property<String>

    @get:Input
    abstract val appDescription: Property<String>

    @get:Input
    abstract val javaOptions: ListProperty<String>

    /** Options of the image on this platform (macOS: bundle identifier and name). */
    @get:Input
    abstract val imageOptions: ListProperty<String>

    @get:InputFile
    @get:Optional
    @get:PathSensitive(PathSensitivity.NAME_ONLY)
    abstract val icon: RegularFileProperty

    @get:OutputDirectory
    abstract val destination: DirectoryProperty

    @get:Inject
    abstract val exec: ExecOperations

    @get:Inject
    abstract val fs: FileSystemOperations

    @TaskAction
    fun createImage() {
        val target = platform.get()
        val output = destination.get().asFile
        fs.delete { delete(output) }
        val input = temporaryDir.resolve("input")
        fs.sync {
            from(mainJar)
            from(classPath)
            into(input)
        }
        exec.exec {
            executable = jdkTool(javaHome.get().asFile, "jpackage", target)
            args("--type", "app-image", "--dest", output.absolutePath)
            args("--name", appName.get(), "--app-version", appVersion.get())
            args("--vendor", vendor.get(), "--description", appDescription.get())
            args("--input", input.absolutePath, "--main-jar", mainJar.get().asFile.name)
            args("--main-class", mainClass.get())
            args("--runtime-image", runtime.get().asFile.absolutePath)
            javaOptions.get().forEach { args("--java-options", it) }
            args(imageOptions.get())
            if (icon.isPresent) {
                args("--icon", icon.get().asFile.absolutePath)
            }
        }
    }

    companion object {
        /** The application in the jpackage output directory. */
        fun imageOf(output: File, appName: String, platform: PackagingPlatform): File =
            output.resolve(if (platform.isMacOs) "$appName.app" else appName)
    }
}

/** A native installer (jpackage --type deb, msi, exe, dmg...) built from the application image. */
abstract class JPackageInstaller : DefaultTask() {

    @get:Internal
    abstract val javaHome: DirectoryProperty

    @get:Input
    abstract val javaVersion: Property<String>

    @get:Input
    abstract val platform: Property<PackagingPlatform>

    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val imageDirectory: DirectoryProperty

    @get:Input
    abstract val type: Property<String>

    @get:Input
    abstract val appName: Property<String>

    @get:Input
    abstract val appVersion: Property<String>

    @get:Input
    abstract val vendor: Property<String>

    @get:Input
    abstract val appDescription: Property<String>

    /** Options of this installer type (--linux-*, --win-*, --mac-*). */
    @get:Input
    abstract val options: ListProperty<String>

    @get:InputFile
    @get:Optional
    @get:PathSensitive(PathSensitivity.NAME_ONLY)
    abstract val icon: RegularFileProperty

    /** Templates replacing those of jpackage (--resource-dir), e.g. the control file of the .deb. */
    @get:InputDirectory
    @get:Optional
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val resourceDirectory: DirectoryProperty

    /** Renames the installer (jpackage names it after the application only); empty: jpackage's name. */
    @get:Input
    @get:Optional
    abstract val fileName: Property<String>

    @get:OutputDirectory
    abstract val destination: DirectoryProperty

    @get:Inject
    abstract val exec: ExecOperations

    @get:Inject
    abstract val fs: FileSystemOperations

    @TaskAction
    fun createInstaller() {
        val target = platform.get()
        val output = destination.get().asFile
        fs.delete { delete(output) }
        val image = JPackageImage.imageOf(imageDirectory.get().asFile, appName.get(), target)
        exec.exec {
            executable = jdkTool(javaHome.get().asFile, "jpackage", target)
            args("--type", type.get(), "--dest", output.absolutePath)
            args("--name", appName.get(), "--app-version", appVersion.get())
            args("--vendor", vendor.get(), "--description", appDescription.get())
            args("--app-image", image.absolutePath)
            if (icon.isPresent) {
                args("--icon", icon.get().asFile.absolutePath)
            }
            if (resourceDirectory.isPresent) {
                args("--resource-dir", resourceDirectory.get().asFile.absolutePath)
            }
            args(options.get())
        }
        val produced = output.listFiles { file -> file.isFile }.orEmpty()
        if (produced.size != 1) {
            throw GradleException("jpackage produced ${produced.map { it.name }} in $output, expected one installer")
        }
        if (fileName.isPresent) {
            Files.move(produced[0].toPath(), output.resolve(fileName.get()).toPath())
        }
    }
}

/** {@code SHA256SUMS} of the published artifacts (sha256sum format), checked by {@code sha256sum -c}. */
abstract class Sha256Sums : DefaultTask() {

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NAME_ONLY)
    abstract val artifacts: ConfigurableFileCollection

    @get:OutputFile
    abstract val sums: RegularFileProperty

    @TaskAction
    fun write() {
        val lines = artifacts.asFileTree.files.sortedBy { it.name }
            .map { "${sha256(it.toPath())}  ${it.name}" }
        sums.get().asFile.writeText(lines.joinToString("\n", postfix = "\n"))
    }
}
