package net.gazeplay.app;

import javafx.application.Application;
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

    @Option(names = "--windowed", description = "Start in a window instead of full screen.")
    boolean windowed;

    @Option(names = {"-u", "--user"}, description = "v1 profile name (profiles are not supported yet: ignored).", hidden = true)
    String user;

    @Option(names = "--default-user", description = "v1 default profile.", hidden = true)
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
        if (user != null || afsr || bera) {
            log.warn("Profiles and AFSR/BERA distributions are not supported yet by v2: started with the default profile");
        }
        GazePlayApplication.options = new LaunchOptions(game, v1Variant(variant), tracker, windowed);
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

    /** Parsed command line. */
    record LaunchOptions(String game, String variant, String tracker, boolean windowed) {
    }
}
