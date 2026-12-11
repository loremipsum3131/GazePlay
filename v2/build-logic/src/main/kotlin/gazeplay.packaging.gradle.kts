// Packaging of the application (ADR-0006): minimal runtime (jlink), application image and native installer
// (jpackage), built on the OS they target (jpackage does not cross-compile).
//
//   ./gradlew :app:jpackageImage       image in app/build/packaging/image
//   ./gradlew :app:jpackageInstaller   .deb (Linux), .msi (Windows), .dmg (macOS)
//   ./gradlew :app:packageDistribution installer (+ portable .tar.gz on Linux) and SHA256SUMS in
//                                       app/build/packaging/dist
//   -PlegacyDistribution=<dir>         ships a GazePlay 1.x distribution in legacy/ (ADR-0010), with its
//                                       SHA-256 manifest legacy.sha256; nothing by default
//
// JavaFX is linked into the runtime image from the OpenJFX jmods (downloaded over HTTPS, SHA-256 checked
// against gradle/openjfx-jmods.sha256), not shipped as jars: its natives then sit in the runtime image like the
// JDK's, are signed with the application on macOS, and are never extracted to the user's home at run time.

import org.gradle.api.artifacts.component.ModuleComponentIdentifier

plugins {
    java
}

val gazeplayPackaging = extensions.create<GazePlayPackagingExtension>("gazeplayPackaging")

val libs = the<VersionCatalogsExtension>().named("libs")
val javafxVersion = libs.findVersion("javafx").get().requiredVersion

val platform: PackagingPlatform? = try {
    PackagingPlatform.of(System.getProperty("os.name"), System.getProperty("os.arch"))
} catch (unsupported: IllegalStateException) {
    logger.info("No packaging on this platform: {}", unsupported.message)
    null
}

if (platform != null) {
    val target: PackagingPlatform = platform
    val launcher = the<JavaToolchainService>().launcherFor(the<JavaPluginExtension>().toolchain)
    val toolchainHome = launcher.map { it.metadata.installationPath }
    val toolchainVersion = launcher.map { it.metadata.javaRuntimeVersion }

    // OpenJFX jmods of the JavaFX version of the catalog, for this platform.
    val jmodsFile = "openjfx-${javafxVersion}_${target.openjfxClassifier}_bin-jmods.zip"
    val jmodsChecksums = rootDir.resolve("gradle/openjfx-jmods.sha256")
    val jmodsSha256 = providers.fileContents(layout.projectDirectory.file(jmodsChecksums.absolutePath)).asText
        .map { text ->
            text.lines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }
                .map { it.split(Regex("\\s+"), limit = 2) }
                .firstOrNull { it.size == 2 && it[1] == jmodsFile }?.get(0)
                ?: throw GradleException("No SHA-256 for $jmodsFile in $jmodsChecksums: add it after checking it")
        }

    val downloadOpenjfxJmods = tasks.register<VerifiedDownload>("downloadOpenjfxJmods") {
        description = "Downloads the OpenJFX jmods of this platform (HTTPS, SHA-256 checked)."
        url = "https://download2.gluonhq.com/openjfx/$javafxVersion/$jmodsFile"
        sha256 = jmodsSha256
        destination = layout.buildDirectory.file("packaging/downloads/$jmodsFile")
    }

    val openjfxJmods = tasks.register<Sync>("openjfxJmods") {
        description = "Extracts the OpenJFX jmods."
        from(downloadOpenjfxJmods.map { zipTree(it.destination) }) {
            include("**/*.jmod")
            eachFile { relativePath = RelativePath(true, name) }
        }
        includeEmptyDirs = false
        into(layout.buildDirectory.dir("packaging/openjfx-jmods"))
    }

    // Jars of the application. JavaFX comes from the runtime image; the Tobii JNI bridge, which carries the
    // Tobii natives, ships only where they exist (Windows x64, Linux x64: GAZE-COMPAT rule 1). Elsewhere the
    // Tobii source reports the tracker as unsupported without ever loading the bridge.
    val runtimeClasspath = configurations.named("runtimeClasspath")
    val tobiiNatives = target.tobiiNatives
    val packagedJars = files(runtimeClasspath.map { classpath ->
        classpath.incoming.artifactView {
            componentFilter { id ->
                !(id is ModuleComponentIdentifier &&
                    (id.group == "org.openjfx" || (!tobiiNatives && id.module == "TobiiStreamEngineForJava")))
            }
        }.files
    })
    val javafxJars = files(runtimeClasspath.map { classpath ->
        classpath.incoming.artifactView {
            componentFilter { id -> id is ModuleComponentIdentifier && id.group == "org.openjfx" }
        }.files
    })
    val mainJar = tasks.named<Jar>("jar").flatMap { it.archiveFile }

    val checkRuntimeModules = tasks.register<CheckRuntimeModules>("checkRuntimeModules") {
        description = "Checks with jdeps that the runtime image has every module the packaged jars need."
        group = "verification"
        javaHome.set(toolchainHome)
        javaVersion = toolchainVersion
        jars.from(mainJar, packagedJars)
        this.javafxJars.from(javafxJars)
        modules.addAll(gazeplayPackaging.jdkModules)
        modules.addAll(gazeplayPackaging.javafxModules)
        platform = target
        report = layout.buildDirectory.file("packaging/runtime-modules.txt")
    }

    val jlinkRuntime = tasks.register<JLinkRuntime>("jlinkRuntime") {
        description = "Links the minimal Java runtime (JDK modules measured with jdeps, JavaFX jmods)."
        group = "distribution"
        dependsOn(checkRuntimeModules)
        javaHome.set(toolchainHome)
        javaVersion = toolchainVersion
        javafxJmods.fileProvider(openjfxJmods.map { it.destinationDir })
        modules.addAll(gazeplayPackaging.jdkModules)
        modules.addAll(gazeplayPackaging.javafxModules)
        locales = gazeplayPackaging.locales
        platform = target
        runtime = layout.buildDirectory.dir("packaging/runtime")
    }

    val iconFile = layout.projectDirectory.file(when {
        target.isWindows -> "src/packaging/windows/GazePlay.ico"
        target.isMacOs -> "src/packaging/macos/GazePlay.icns"
        else -> "src/packaging/linux/GazePlay.png"
    })
    val legacyDistribution = providers.gradleProperty("legacyDistribution")

    val jpackageImage = tasks.register<JPackageImage>("jpackageImage") {
        description = "Builds the application image (jpackage app-image), with -PlegacyDistribution=<dir> in legacy/."
        group = "distribution"
        javaHome.set(toolchainHome)
        javaVersion = toolchainVersion
        platform = target
        runtime = jlinkRuntime.flatMap { it.runtime }
        this.mainJar = mainJar
        classPath.from(packagedJars)
        mainClass = gazeplayPackaging.mainClass
        appName = gazeplayPackaging.appName
        appVersion = gazeplayPackaging.appVersion
        vendor = gazeplayPackaging.vendor
        appDescription = gazeplayPackaging.appDescription
        javaOptions = gazeplayPackaging.javaOptions
        if (target.isMacOs) {
            // Info.plist of the bundle; the dmg built from the image takes them from there.
            imageOptions.addAll("--mac-package-identifier", "net.gazeplay.GazePlay", "--mac-package-name", "GazePlay")
        }
        if (iconFile.asFile.isFile) {
            icon = iconFile
        }
        legacyDistribution.orNull?.let { path ->
            val directory = file(path)
            if (!directory.isAbsolute || !directory.isDirectory) {
                throw GradleException("-PlegacyDistribution must name an existing directory: $path")
            }
            this.legacyDistribution = directory
        }
        destination = layout.buildDirectory.dir("packaging/image")
    }

    val installerType = when {
        target.isWindows -> "msi"
        target.isMacOs -> "dmg"
        else -> "deb"
    }
    val jpackageInstaller = tasks.register<JPackageInstaller>("jpackageInstaller") {
        description = "Builds the native installer of this platform ($installerType) from the application image."
        group = "distribution"
        javaHome.set(toolchainHome)
        javaVersion = toolchainVersion
        platform = target
        imageDirectory = jpackageImage.flatMap { it.destination }
        type = installerType
        appName = gazeplayPackaging.appName
        appVersion = gazeplayPackaging.appVersion
        vendor = gazeplayPackaging.vendor
        appDescription = gazeplayPackaging.appDescription
        // Windows and macOS take the icon from the image (launcher, bundle); Linux needs it for the .desktop.
        if (target.isLinux && iconFile.asFile.isFile) {
            icon = iconFile
        }
        if (target.isLinux) {
            // The .deb control file lists its dependencies explicitly: jpackage would derive them from every
            // library of the image, among which the JavaFX media plugins for each FFmpeg version (54 to 61). The
            // package would then require the FFmpeg (and the t64 package names) of the build machine only.
            resourceDirectory = layout.projectDirectory.dir("src/packaging/linux/deb")
        }
        when {
            target.isLinux -> options.addAll(
                "--linux-package-name", "gazeplay",
                "--linux-app-category", "education",
                "--linux-menu-group", "Education",
                "--linux-shortcut",
            )
            target.isWindows -> {
                options.addAll("--win-menu", "--win-menu-group", "GazePlay", "--win-shortcut", "--win-dir-chooser")
                options.addAll(gazeplayPackaging.windowsUpgradeUuid.map { listOf("--win-upgrade-uuid", it) })
            }
        }
        if (!target.isLinux) {
            // jpackage names the msi and the dmg after the application only: the platform is added.
            fileName = gazeplayPackaging.appName.zip(gazeplayPackaging.appVersion) { name, version ->
                "$name-$version-${target.id}.$installerType"
            }
        }
        destination = layout.buildDirectory.dir("packaging/installer")
    }

    val distribution = layout.buildDirectory.dir("packaging/dist")
    val artifacts = files(jpackageInstaller.flatMap { it.destination })

    if (target.isLinux) {
        val portableArchive = tasks.register<Tar>("portableArchive") {
            description = "Builds the portable archive of the application image (tar.gz, no installation)."
            group = "distribution"
            from(jpackageImage.flatMap { it.destination })
            compression = Compression.GZIP
            archiveFileName = gazeplayPackaging.appName.zip(gazeplayPackaging.appVersion) { name, version ->
                "$name-$version-${target.id}.tar.gz"
            }
            destinationDirectory = layout.buildDirectory.dir("packaging/archive")
            isPreserveFileTimestamps = false
            isReproducibleFileOrder = true
        }
        artifacts.from(portableArchive)
    }

    val sha256Sums = tasks.register<Sha256Sums>("sha256Sums") {
        description = "Writes the SHA-256 of the installers (SHA256SUMS)."
        this.artifacts.from(artifacts)
        sums = layout.buildDirectory.file("packaging/sums/SHA256SUMS-${target.id}")
    }

    tasks.register<Sync>("packageDistribution") {
        description = "Gathers the installers of this platform and their SHA-256 in build/packaging/dist."
        group = "distribution"
        from(artifacts)
        from(sha256Sums)
        into(distribution)
    }
}
