package net.gazeplay.legacy;

import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Command line that starts one v1 game in its own process: the same command v1 used for each game
 * ({@code GameMenuController.createBuilder}), so the game runs exactly as in v1, with v1's own eye-tracker
 * support (GAZE-COMPAT rule 1). Arguments are passed as a list, never through a shell.
 */
public final class LegacyLaunch {

    static final String MAIN_CLASS = "net.gazeplay.GazePlayLauncher";
    /**
     * Variants that v1 writes ({@code IGameVariant.toString}); the enum form is restricted to the game packages,
     * because v1 initialises the named class before checking that it is an enum.
     */
    private static final Pattern VARIANT = Pattern.compile(
        "EnumGameVariant:net\\.gazeplay\\.games\\.[A-Za-z0-9_.$]+:[A-Za-z0-9_]+"
            + "|(StringGameVariant|IntGameVariant|IntStringGameVariant|DimensionGameVariant|MathGameVariant"
            + "|DimensionDifficultyGameVariant)(:[\\p{L}\\p{N} _.-]+)+");
    /**
     * A profile is a folder of {@code profiles/}: a simple name (v1 does not check it). Same rule as
     * {@code Profiles.isValidName} in the core: decimal digits only (no {@code COM¹}).
     */
    private static final Pattern USER = Pattern.compile("[\\p{L}\\p{Nd}_][\\p{L}\\p{Nd} _'().-]{0,63}");
    /** Names Windows reserves for devices, whatever the extension. */
    private static final java.util.Set<String> WINDOWS_DEVICES = java.util.Set.of("CON", "PRN", "AUX", "NUL",
        "COM1", "COM2", "COM3", "COM4", "COM5", "COM6", "COM7", "COM8", "COM9",
        "LPT1", "LPT2", "LPT3", "LPT4", "LPT5", "LPT6", "LPT7", "LPT8", "LPT9");
    /** Variables that would change how the 1.x Java runtime starts (agents, options). */
    static final List<String> REMOVED_VARIABLES = List.of("_JAVA_OPTIONS", "JAVA_TOOL_OPTIONS", "JDK_JAVA_OPTIONS");

    private LegacyLaunch() {
    }

    /**
     * The command that starts {@code game}.
     *
     * @param installation v1 distribution
     * @param game         game to start
     * @param variant      v1 variant ({@code EnumGameVariant:...:TOP}) or null: v1 then asks for it
     * @param user         v1 profile name, or null for the default profile
     * @param userHome     home directory of the GazePlay data ({@code user.home} of this process), so that both
     *                     versions use the same settings and statistics
     * @param width        width of the window in v2 windowed mode (v1 {@code --width}), 0 in full screen
     * @param height       height of the window in v2 windowed mode (v1 {@code --height}), 0 in full screen
     * @throws IllegalArgumentException if the variant or the profile name is not one v1 could have written
     */
    public static List<String> command(LegacyInstallation installation, LegacyGame game, String variant, String user,
                                       Path userHome, int width, int height) {
        Objects.requireNonNull(game, "game");
        if (variant != null && !variant.isBlank() && !isValidVariant(variant)) {
            throw new IllegalArgumentException("Not a GazePlay 1.x variant: " + variant);
        }
        if (user != null && !user.isBlank() && !isValidUser(user)) {
            throw new IllegalArgumentException("Not a GazePlay 1.x profile name: " + user);
        }
        List<String> command = new ArrayList<>(List.of(
            installation.java().toString(),
            // Exactly the v1 child process (GameMenuController.createBuilder): GTK 2, default heap.
            "-Djdk.gtk.version=2",
            // Accepted by Java 17: silences the native-access warning of the Tobii JNI bridge on newer runtimes.
            "--enable-native-access=ALL-UNNAMED",
            "-Duser.home=" + userHome.toAbsolutePath(),
            "-cp", installation.lib() + File.separator + "*",
            MAIN_CLASS));
        if (user == null || user.isBlank()) {
            command.add("--default-user");
        } else {
            command.add("--user");
            command.add(user);
        }
        command.add("--game");
        command.add(game.nameCode());
        if (variant != null && !variant.isBlank()) {
            command.add("--variant");
            command.add(variant);
        }
        if (width > 0 && height > 0) {
            command.addAll(List.of("--height", String.valueOf(height), "--width", String.valueOf(width)));
        }
        return List.copyOf(command);
    }

    /** Whether {@code variant} is a variant written by v1 for a game. */
    public static boolean isValidVariant(String variant) {
        return VARIANT.matcher(variant).matches();
    }

    /**
     * Whether {@code user} is a simple profile name (no path, no option), with the rules of the profiles of the
     * core ({@code Profiles.isValidName}): no trailing dot or space, no Windows device name.
     */
    public static boolean isValidUser(String user) {
        if (user == null || !USER.matcher(user).matches() || user.contains("..")
            || user.endsWith(".") || user.endsWith(" ")) {
            return false;
        }
        int dot = user.indexOf('.');
        String base = (dot < 0 ? user : user.substring(0, dot)).trim().toUpperCase(java.util.Locale.ROOT);
        return !WINDOWS_DEVICES.contains(base);
    }

    /**
     * Starts the command in the 1.x distribution, with {@link #environment} applied, once the distribution has
     * been checked against its manifest ({@link LegacyInstallation#verify()}: reads every file, so never call
     * this on the JavaFX thread).
     *
     * @throws java.io.IOException when the distribution differs from its manifest (details logged) or the
     *                             process cannot start
     */
    public static Process start(LegacyInstallation installation, List<String> command, Path userHome)
        throws java.io.IOException {
        List<String> problems = installation.verify();
        if (!problems.isEmpty()) {
            throw new java.io.IOException("GazePlay 1.x distribution " + installation.home()
                + " differs from its manifest (" + problems.size() + " problem(s)): not started");
        }
        ProcessBuilder builder = new ProcessBuilder(command).directory(installation.home().toFile()).inheritIO();
        environment(builder.environment(), userHome, isWindows());
        return builder.start();
    }

    /**
     * Environment of the 1.x processes, inherited by the process that the 1.x variant dialog starts:
     * <ul>
     *   <li>no variable that would change how Java starts, except ours: {@code JAVA_TOOL_OPTIONS} carries
     *       {@code user.home} to that process, which v1 starts with {@code -Djdk.gtk.version=2} only (skipped
     *       when the path contains white space, which these options cannot carry: the default home is used);</li>
     *   <li>Windows: {@code LocalAppData} points to a folder of the bridge. The Tobii JNI library extracts its
     *       DLLs to {@code %LocalAppData%\.tobiiStreamEngineForJava} and overwrites them in every JVM; GazePlay 2
     *       has them loaded, so Windows would refuse the copy and the 1.x game would see a gaze frozen at the
     *       centre. No other v1 code reads {@code LocalAppData}.</li>
     * </ul>
     */
    static void environment(Map<String, String> environment, Path userHome, boolean windows) {
        REMOVED_VARIABLES.forEach(environment::remove);
        String home = userHome.toAbsolutePath().toString();
        if (home.chars().noneMatch(Character::isWhitespace)) {
            environment.put("JAVA_TOOL_OPTIONS", "-Duser.home=" + home);
        }
        if (windows) {
            String local = environment.entrySet().stream()
                .filter(entry -> entry.getKey().equalsIgnoreCase("LocalAppData"))
                .map(Map.Entry::getValue).findFirst()
                .orElse(home + "\\AppData\\Local");
            environment.keySet().removeIf(key -> key.equalsIgnoreCase("LocalAppData"));
            environment.put("LOCALAPPDATA", local + "\\GazePlay\\legacy-tobii");
        }
    }

    private static boolean isWindows() {
        return System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT).startsWith("windows");
    }
}
