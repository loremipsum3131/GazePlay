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
    /** Name of a named profile, written by v1 when it creates the profile. */
    public static final String USER_NAME = "USER_NAME";
    /** Picture of a named profile (absolute path). */
    public static final String USER_PICTURE = "USER_PICTURE";
    /** User files folder (absolute path); v1 sets it to {@code profiles/<name>/files} for a new profile. */
    public static final String FILE_DIR = "FILE_DIR";

    private SettingKeys() {
    }
}
