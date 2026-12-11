package net.gazeplay.legacy;

import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Command line that starts one v1 game in its own process: the same command v1 used for each game
 * ({@code GameMenuController.createBuilder}), so the game runs exactly as in v1, with v1's own eye-tracker
 * support (GAZE-COMPAT rule 1). Arguments are passed as a list, never through a shell.
 */
public final class LegacyLaunch {

    static final String MAIN_CLASS = "net.gazeplay.GazePlayLauncher";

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
     */
    public static List<String> command(LegacyInstallation installation, LegacyGame game, String variant, String user,
                                       Path userHome) {
        Objects.requireNonNull(game, "game");
        List<String> command = new ArrayList<>(List.of(
            installation.java().toString(),
            // v1 child processes: GTK 2 (GameMenuController), memory and exports of the v1 launch scripts.
            "-Djdk.gtk.version=2",
            "-Xms256m", "-Xmx1g",
            "--add-exports=javafx.base/com.sun.javafx.collections=ALL-UNNAMED",
            // The Tobii JNI bridge loads native code: allowed explicitly on recent Java versions.
            "--enable-native-access=ALL-UNNAMED",
            "-Dlogging.appender.console.level=OFF",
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
        return List.copyOf(command);
    }
}
