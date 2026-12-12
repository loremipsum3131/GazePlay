package net.gazeplay.sdk.mascot;

import java.io.IOException;
import java.io.InputStream;
import java.util.EnumMap;
import java.util.Map;

/**
 * The 15 emotion files of the kit, read and checked once per run (immutable afterwards, shared by every
 * {@link MascotView}; each view builds its own nodes). Reading them is a few milliseconds of class-path I/O:
 * {@link #preload()} lets the application do it off the JavaFX thread.
 */
public final class MascotLibrary {

    /** Folder of the emotion files in the SDK resources. */
    static final String FOLDER = "/net/gazeplay/sdk/mascot/emotions/";

    private MascotLibrary() {
    }

    /** Initialised on first use (holder idiom): read once, never changed. */
    private static final class Holder {
        static final Map<Emotion, EmotionModel> MODELS = load();
    }

    /** Reads and checks every emotion file now (any thread), if not done yet. */
    public static void preload() {
        model(Emotion.NEUTRAL);
    }

    static EmotionModel model(Emotion emotion) {
        return Holder.MODELS.get(emotion);
    }

    private static Map<Emotion, EmotionModel> load() {
        Map<Emotion, EmotionModel> models = new EnumMap<>(Emotion.class);
        for (Emotion emotion : Emotion.values()) {
            String path = FOLDER + emotion.resourceName();
            try (InputStream input = MascotLibrary.class.getResourceAsStream(path)) {
                if (input == null) {
                    throw new MascotFormatException(path + ": missing from the SDK resources");
                }
                models.put(emotion, EmotionModel.of(emotion, MascotSvg.parse(input, path)));
            } catch (IOException e) {
                throw new MascotFormatException(path + ": cannot be read", e);
            }
        }
        return java.util.Collections.unmodifiableMap(models);
    }
}
