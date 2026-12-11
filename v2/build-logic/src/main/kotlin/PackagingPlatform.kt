import java.util.Locale

/**
 * The platform the packaging tasks build for: always the machine running Gradle, since jpackage does not
 * cross-compile (ADR-0006). Each CI runner builds the installers of its own OS and architecture.
 */
enum class PackagingPlatform(
    /** Classifier of the OpenJFX jmods bundle (download2.gluonhq.com). */
    val openjfxClassifier: String,
    /** Suffix of the artifact names. */
    val id: String,
    /** The Tobii Stream Engine natives of the JNI bridge exist for this platform (GAZE-COMPAT rule 1). */
    val tobiiNatives: Boolean,
) {
    LINUX_X64("linux-x64", "linux-x64", true),
    LINUX_AARCH64("linux-aarch64", "linux-aarch64", false),
    WINDOWS_X64("windows-x64", "windows-x64", true),
    MACOS_X64("osx-x64", "macos-x64", false),
    MACOS_AARCH64("osx-aarch64", "macos-aarch64", false);

    val isWindows get() = this == WINDOWS_X64
    val isMacOs get() = this == MACOS_X64 || this == MACOS_AARCH64
    val isLinux get() = this == LINUX_X64 || this == LINUX_AARCH64

    /** File name extension of the executables of this platform. */
    val exe get() = if (isWindows) ".exe" else ""

    companion object {
        fun of(osName: String, osArch: String): PackagingPlatform {
            val os = osName.lowercase(Locale.ROOT)
            val arch = osArch.lowercase(Locale.ROOT)
            val x64 = arch == "amd64" || arch == "x86_64"
            val arm64 = arch == "aarch64" || arch == "arm64"
            return when {
                os.startsWith("linux") && x64 -> LINUX_X64
                os.startsWith("linux") && arm64 -> LINUX_AARCH64
                os.startsWith("windows") && x64 -> WINDOWS_X64
                os.startsWith("mac") && x64 -> MACOS_X64
                os.startsWith("mac") && arm64 -> MACOS_AARCH64
                else -> throw IllegalStateException("No GazePlay package for $osName $osArch (ADR-0005)")
            }
        }
    }
}
