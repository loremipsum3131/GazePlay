package net.gazeplay.core.sing;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;

/**
 * "Let's sing" for a profile (ADR-0017, v2-only keys of its {@code GazePlay.properties}, ignored by v1):
 * <ul>
 *   <li>{@code SING_ENABLED}: {@code false} by default. It opens YouTube videos on the Internet: the caregiver
 *       turns it on, and until then neither the home tile nor any connection exists;</li>
 *   <li>{@code SING_VIDEOS}: the videos, see {@link SingVideos}; {@link SingVideos#DEFAULT} when missing.</li>
 * </ul>
 *
 * @param enabled whether the home screen shows the "Let's sing" tile
 * @param videos  the videos of its screen, in order
 */
public record SingSettings(boolean enabled, List<SingVideo> videos) {

    public static final String ENABLED_KEY = "SING_ENABLED";
    public static final String VIDEOS_KEY = "SING_VIDEOS";

    /** A profile that never turned it on. */
    public static final SingSettings DEFAULT = new SingSettings(false, SingVideos.DEFAULT);

    public SingSettings {
        videos = List.copyOf(Objects.requireNonNull(videos, "videos"));
    }

    /** The settings of a profile's raw keys; only {@code true} turns it on. */
    public static SingSettings read(Properties p) {
        String enabled = p.getProperty(ENABLED_KEY);
        return new SingSettings(enabled != null && enabled.strip().toLowerCase(Locale.ROOT).equals("true"),
            SingVideos.parse(p.getProperty(VIDEOS_KEY)));
    }

    /** The keys to write for these settings. */
    public Map<String, String> keys() {
        Map<String, String> keys = new LinkedHashMap<>();
        keys.put(ENABLED_KEY, Boolean.toString(enabled));
        keys.put(VIDEOS_KEY, SingVideos.format(videos));
        return keys;
    }
}
