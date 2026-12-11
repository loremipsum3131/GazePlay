package net.gazeplay.app;

import javafx.application.Application;
import net.gazeplay.core.gaze.GazeSources;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

import java.util.List;
import java.util.concurrent.Callable;

/**
 * Entry point. Accepts the v1 command line, including the shortcuts written by v1
 * ({@code --default-user --game "ColoredBubbles" --variant "EnumGameVariant:...:TOP"}) and the profile
 * flags of the v1 launch scripts. An unknown option is logged, never a reason not to start.
 */
@Command(name = "gazeplay", mixinStandardHelpOptions = true, description = "Eye-tracking games.")
public final class Launcher implements Callable<Integer> {

    private static final Logger log = LoggerFactory.getLogger(Launcher.class);

    @Option(names = {"-g", "--game"}, description = "Start this game directly (v2 id or v1 name, e.g. bubbles or ColoredBubbles).")
    String game;

    @Option(names = {"-v", "--variant"}, description = "Variant of --game (e.g. TOP; the v1 form EnumGameVariant:...:TOP is accepted).")
    String variant;

    @Option(names = "--tracker", description = "Override EYE_TRACKER: mouse_control, tobii.")
    String tracker;

    @Option(names = "--tobii-backend", description = "Tobii binding: jni (default, the GazePlay 1.x library) or ffm "
        + "(Stream Engine called directly; experimental until validated on hardware). Same as -Dgazeplay.tobii.backend.")
    String tobiiBackend;

    @Option(names = "--gaze-cursor", arity = "0..1", fallbackValue = "true", description = "The mouse pointer is moved "
        + "by the gaze through another program (TD Control): menu tiles ignore its clicks and the in-game home button "
        + "asks for a confirmation (true) or is replaced by the quit key (keyboard). Same as GAZE_DRIVEN_CURSOR.")
    String gazeCursor;

    @Option(names = "--windowed", description = "Start in a window instead of full screen.")
    boolean windowed;

    @Option(names = {"-u", "--user"}, description = "Profile to use (folder of ~/GazePlay/profiles, created if needed"
        + " as in v1); the profile screen is not shown.")
    String user;

    @Option(names = "--default-user", description = "Use the default profile (~/GazePlay/GazePlay.properties); the"
        + " profile screen is not shown.")
    boolean defaultUser;

    @Option(names = "--afsrgazeplay", description = "v1 AFSR distribution profile (not supported yet: ignored).", hidden = true)
    boolean afsr;

    @Option(names = "--bera", description = "v1 BERA distribution profile (not supported yet: ignored).", hidden = true)
    boolean bera;

    @CommandLine.Unmatched
    List<String> unmatched;

    public static void main(String[] args) {
        CommandLine commandLine = new CommandLine(new Launcher());
        commandLine.setUnmatchedArgumentsAllowed(true);
        int exitCode = commandLine.execute(args);
        if (exitCode != 0) {
            System.exit(exitCode);
        }
    }

    @Override
    public Integer call() {
        if (unmatched != null && !unmatched.isEmpty()) {
            log.warn("Ignored command-line arguments: {}", unmatched);
        }
        if (afsr || bera) {
            log.warn("AFSR/BERA distributions are not supported yet by v2: ignored");
        }
        if (tobiiBackend != null) {
            // Read by GazeSources when the tracker source is created; the default (jni) is unchanged without it.
            System.setProperty(GazeSources.TOBII_BACKEND_PROPERTY, tobiiBackend);
        }
        GazePlayApplication.options = new LaunchOptions(game, variant, tracker, windowed, user, defaultUser, gazeCursor);
        Application.launch(GazePlayApplication.class);
        return 0;
    }

    /** {@code EnumGameVariant:net.gazeplay...BubblesGameVariant:TOP} (v1 shortcut) becomes {@code TOP}. */
    static String v1Variant(String value) {
        if (value == null) {
            return null;
        }
        int separator = value.lastIndexOf(':');
        return separator >= 0 ? value.substring(separator + 1) : value;
    }

    /**
     * Parsed command line.
     *
     * @param variant as given: the v1 form ({@code EnumGameVariant:...:TOP}) is kept for GazePlay 1.x games,
     *                {@link #v2Variant()} gives the variant name for v2 games
     */
    record LaunchOptions(String game, String variant, String tracker, boolean windowed, String user,
                         boolean defaultUser, String gazeCursor) {

        String v2Variant() {
            return v1Variant(variant);
        }
    }
}
