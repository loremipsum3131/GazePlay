package net.gazeplay.sdk;

import net.gazeplay.sdk.mascot.MascotPreferences;

import java.time.Duration;
import java.util.Locale;
import java.util.Objects;

/**
 * User settings a game may read. Values and defaults are those of v1 ({@code Configuration}).
 *
 * @param fixationLength      {@code FIXATION_LENGTH}, default 2000 ms
 * @param animationSpeedRatio {@code ANIMATION_SPEED_RATIO}, default 1 (higher is faster)
 * @param effectsVolume       {@code EFFECTS_VOLUME}, 0..1, default 0.25
 * @param musicVolume         {@code MUSIC_VOLUME}, 0..1, default 0.25
 * @param backgroundEnabled   {@code BACKGROUND_ENABLED}, default true
 * @param backgroundStyle     {@code BACKGROUND_STYLE}, default {@link BackgroundStyle#DARK}
 * @param elementSize         {@code ELEMENT_SIZE}, default 100
 * @param locale              {@code LANGUAGE} / {@code COUNTRY}
 * @param rewardSoundEnabled  {@code REWARD_SOUND_ENABLED}, default true: applause of {@link GameContext#celebrate}
 * @param progressBarColor    {@code PROGRESS_BAR_COLOR}, a CSS colour, default {@code YELLOW}: colour of the v1
 *                            fixation gauges ({@code ProgressIndicator}), chosen by users with low vision
 * @param progressBarSize     {@code PROGRESS_BAR_SIZE}, default 100: size of the gauges, in % of the v1 size
 * @param questionLength      {@code QUESTION_LENGTH}, default 5000 ms: how long a question stays on screen before
 *                            the answers (WhereIsIt, Letters)
 * @param questionReaskedOnFail {@code QUESTION_REASKED_ON_FAIL}, default true: the question is asked again after a
 *                            wrong answer
 * @param userName            {@code USER_NAME} of the profile, empty when the profile does not give one
 * @param mascot              {@code MASCOT_*} preferences of the profile (v2 only, ADR-0016), default
 *                            {@link MascotPreferences#DEFAULT}
 */
public record Settings(
    Duration fixationLength,
    double animationSpeedRatio,
    double effectsVolume,
    double musicVolume,
    boolean backgroundEnabled,
    BackgroundStyle backgroundStyle,
    int elementSize,
    Locale locale,
    boolean rewardSoundEnabled,
    String progressBarColor,
    int progressBarSize,
    Duration questionLength,
    boolean questionReaskedOnFail,
    String userName,
    MascotPreferences mascot) {

    /** v1 default gauge colour. */
    public static final String DEFAULT_PROGRESS_BAR_COLOR = "YELLOW";
    /** v1 default {@code QUESTION_LENGTH}. */
    public static final Duration DEFAULT_QUESTION_LENGTH = Duration.ofSeconds(5);

    public Settings {
        Objects.requireNonNull(questionLength, "questionLength");
        if (questionLength.isNegative()) {
            throw new IllegalArgumentException("questionLength must not be negative: " + questionLength);
        }
        Objects.requireNonNull(userName, "userName");
        Objects.requireNonNull(mascot, "mascot");
        Objects.requireNonNull(progressBarColor, "progressBarColor");
        if (!progressBarColor.matches("#?[A-Za-z0-9]{1,32}")) {
            throw new IllegalArgumentException("progressBarColor must be a CSS colour name or #hex: " + progressBarColor);
        }
        if (progressBarSize <= 0) {
            throw new IllegalArgumentException("progressBarSize must be positive: " + progressBarSize);
        }
        Objects.requireNonNull(fixationLength, "fixationLength");
        Objects.requireNonNull(backgroundStyle, "backgroundStyle");
        Objects.requireNonNull(locale, "locale");
        if (fixationLength.isNegative() || fixationLength.isZero()) {
            throw new IllegalArgumentException("fixationLength must be positive: " + fixationLength);
        }
        if (!(animationSpeedRatio > 0)) {
            throw new IllegalArgumentException("animationSpeedRatio must be positive: " + animationSpeedRatio);
        }
    }

    /** Settings with the default mascot preferences. */
    public Settings(Duration fixationLength, double animationSpeedRatio, double effectsVolume, double musicVolume,
                    boolean backgroundEnabled, BackgroundStyle backgroundStyle, int elementSize, Locale locale,
                    boolean rewardSoundEnabled, String progressBarColor, int progressBarSize, Duration questionLength,
                    boolean questionReaskedOnFail, String userName) {
        this(fixationLength, animationSpeedRatio, effectsVolume, musicVolume, backgroundEnabled, backgroundStyle,
            elementSize, locale, rewardSoundEnabled, progressBarColor, progressBarSize, questionLength,
            questionReaskedOnFail, userName, MascotPreferences.DEFAULT);
    }

    /** Settings with the v1 question defaults (5 s, asked again after a wrong answer) and no user name. */
    public Settings(Duration fixationLength, double animationSpeedRatio, double effectsVolume, double musicVolume,
                    boolean backgroundEnabled, BackgroundStyle backgroundStyle, int elementSize, Locale locale,
                    boolean rewardSoundEnabled, String progressBarColor, int progressBarSize) {
        this(fixationLength, animationSpeedRatio, effectsVolume, musicVolume, backgroundEnabled, backgroundStyle,
            elementSize, locale, rewardSoundEnabled, progressBarColor, progressBarSize, DEFAULT_QUESTION_LENGTH, true,
            "");
    }

    /** Settings with the reward sound enabled and the v1 gauge (yellow, 100 %). */
    public Settings(Duration fixationLength, double animationSpeedRatio, double effectsVolume, double musicVolume,
                    boolean backgroundEnabled, BackgroundStyle backgroundStyle, int elementSize, Locale locale) {
        this(fixationLength, animationSpeedRatio, effectsVolume, musicVolume, backgroundEnabled, backgroundStyle,
            elementSize, locale, true, DEFAULT_PROGRESS_BAR_COLOR, 100);
    }

    /**
     * CSS style giving a v1 gauge ({@code ProgressIndicator}) the user's colour, as v1
     * {@code setStyle(" -fx-progress-color: " + getProgressBarColor())}.
     */
    public String progressBarStyle() {
        return " -fx-progress-color: " + progressBarColor;
    }

    /** v1 defaults. */
    public static Settings defaults() {
        return new Settings(Duration.ofSeconds(2), 1, 0.25, 0.25, true, BackgroundStyle.DARK, 100, Locale.ENGLISH);
    }
}
