package net.gazeplay.core.session;

import javafx.scene.media.AudioClip;
import net.gazeplay.sdk.Assets;
import net.gazeplay.sdk.Audio;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.Map;

/**
 * Sound effects as {@link AudioClip}s (decoded once, played without creating a media player per sound:
 * v1 created a {@code MediaPlayer} per effect and never disposed it). Clips are stopped when the session ends.
 */
public final class ClipAudio implements Audio {

    private static final Logger log = LoggerFactory.getLogger(ClipAudio.class);

    private final Assets assets;
    private final double volume;
    private final Map<String, AudioClip> clips = new HashMap<>();
    private final java.util.Set<String> failed = new java.util.HashSet<>();

    public ClipAudio(Assets assets, double volume) {
        this.assets = assets;
        this.volume = volume;
    }

    @Override
    public void play(String path) {
        if (volume <= 0 || failed.contains(path)) {
            return;
        }
        try {
            clips.computeIfAbsent(path, p -> new AudioClip(assets.url(p))).play(volume);
        } catch (RuntimeException e) {
            // A missing codec (Linux without libav) must not break the game; reported once per sound.
            failed.add(path);
            log.warn("Cannot play {}: sound disabled for this game", path, e);
        }
    }

    /** Stops every clip of the session. */
    public void stopAll() {
        clips.values().forEach(AudioClip::stop);
        clips.clear();
    }
}
