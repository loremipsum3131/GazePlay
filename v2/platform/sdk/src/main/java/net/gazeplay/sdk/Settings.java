package net.gazeplay.sdk;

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
    boolean rewardSoundEnabled) {

    public Settings {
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

    /** Settings with the reward sound enabled (v1 default). */
    public Settings(Duration fixationLength, double animationSpeedRatio, double effectsVolume, double musicVolume,
                    boolean backgroundEnabled, BackgroundStyle backgroundStyle, int elementSize, Locale locale) {
        this(fixationLength, animationSpeedRatio, effectsVolume, musicVolume, backgroundEnabled, backgroundStyle,
            elementSize, locale, true);
    }

    /** v1 defaults. */
    public static Settings defaults() {
        return new Settings(Duration.ofSeconds(2), 1, 0.25, 0.25, true, BackgroundStyle.DARK, 100, Locale.ENGLISH);
    }
}
