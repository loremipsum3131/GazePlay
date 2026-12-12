package net.gazeplay.core.settings;

/** Keys of the v1 {@code GazePlay.properties} that GazePlay 2 writes (v1 {@code Configuration}). */
public final class SettingKeys {

    public static final String LANGUAGE = "LANGUAGE";
    public static final String COUNTRY = "COUNTRY";
    /** {@code mouse_control}, {@code tobii} or {@code eyetribe}. */
    public static final String EYE_TRACKER = "EYE_TRACKER";
    /** Milliseconds. */
    public static final String FIXATION_LENGTH = "FIXATION_LENGTH";
    public static final String ANIMATION_SPEED_RATIO = "ANIMATION_SPEED_RATIO";
    /** 0..1. */
    public static final String EFFECTS_VOLUME = "EFFECTS_VOLUME";
    /** 0..1. */
    public static final String MUSIC_VOLUME = "MUSIC_VOLUME";
    public static final String BACKGROUND_ENABLED = "BACKGROUND_ENABLED";
    /** {@code LIGHT} or {@code DARK}. */
    public static final String BACKGROUND_STYLE = "BACKGROUND_STYLE";
    /** A CSS colour name (v1 offers RED, ORANGE, YELLOW, LIMEGREEN, CYAN, DODGERBLUE, VIOLET). */
    public static final String PROGRESS_BAR_COLOR = "PROGRESS_BAR_COLOR";
    /** Percentage of the v1 gauge size. */
    public static final String PROGRESS_BAR_SIZE = "PROGRESS_BAR_SIZE";
    /** v2 only: {@code false}, {@code true} or {@code keyboard}. */
    public static final String GAZE_DRIVEN_CURSOR = "GAZE_DRIVEN_CURSOR";
    /** v2 only (ADR-0012): {@code full} (default), {@code summary} or {@code none}. */
    public static final String STATS_RECORDING = "STATS_RECORDING";
    /** v2 only (ADR-0012): days the v2 sessions are kept, {@code 0} (default) for forever. */
    public static final String STATS_RETENTION_DAYS = "STATS_RETENTION_DAYS";
    /** v2 only: ids of the games left out of the home screen, separated by commas (see {@link HiddenGames}). */
    public static final String HIDDEN_GAMES = "HIDDEN_GAMES";
    /** v2 only (ADR-0016): {@code true} (default) or {@code false}, the mascot shown by the games that have one. */
    public static final String MASCOT_ENABLED = "MASCOT_ENABLED";
    /** v2 only (ADR-0016): body colour of the mascot, {@code #RRGGBB}, default {@code #FFB800}. */
    public static final String MASCOT_COLOR = "MASCOT_COLOR";
    /** v2 only (ADR-0016): size of the mascot in % of the size chosen by the game, 50 to 200, default 100. */
    public static final String MASCOT_SIZE = "MASCOT_SIZE";
    /** v2 only (ADR-0016): static halo around the mascot, default {@code false}. */
    public static final String MASCOT_HALO = "MASCOT_HALO";
    /** v2 only (ADR-0016): thicker outline of the mascot, default {@code false}. */
    public static final String MASCOT_HIGH_CONTRAST = "MASCOT_HIGH_CONTRAST";
    /** v2 only (ADR-0016): the mascot never moves, default {@code false}. */
    public static final String MASCOT_REDUCED_MOTION = "MASCOT_REDUCED_MOTION";
    /** v2 only (ADR-0016): BlooBloop greets the player at the start of a game, default {@code false}. */
    public static final String MASCOT_GREETING = "MASCOT_GREETING";
    /** v2 only (ADR-0016): first name greeted, empty for {@code USER_NAME}; personal data, never logged. */
    public static final String MASCOT_GREETING_NAME = "MASCOT_GREETING_NAME";
    /** v2 only (ADR-0017): {@code false} (default) or {@code true}, "Let's sing" opens YouTube videos. */
    public static final String SING_ENABLED = net.gazeplay.core.sing.SingSettings.ENABLED_KEY;
    /** v2 only (ADR-0017): the videos of "Let's sing", see {@link net.gazeplay.core.sing.SingVideos}. */
    public static final String SING_VIDEOS = net.gazeplay.core.sing.SingSettings.VIDEOS_KEY;
    /** Name of a named profile, written by v1 when it creates the profile. */
    public static final String USER_NAME = "USER_NAME";
    /** Picture of a named profile (absolute path). */
    public static final String USER_PICTURE = "USER_PICTURE";
    /** User files folder (absolute path); v1 sets it to {@code profiles/<name>/files} for a new profile. */
    public static final String FILE_DIR = "FILE_DIR";

    private SettingKeys() {
    }
}
