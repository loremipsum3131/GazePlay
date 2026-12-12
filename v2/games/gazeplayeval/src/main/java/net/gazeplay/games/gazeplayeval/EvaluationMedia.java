package net.gazeplay.games.gazeplayeval;

import javafx.scene.image.Image;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.UserFiles;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

/** Pictures and sounds of the items: the user's evaluation folder, or the demonstration's resources. */
interface EvaluationMedia {

    /** The picture {@code name}, decoded to fit {@code width} x {@code height}; empty when unusable. */
    void picture(String name, double width, double height, Consumer<Optional<Image>> then);

    /** Starts loading the sound {@code name}, so that {@link #playSound} plays it without delay. */
    void loadSound(String name);

    /** Plays the sound {@code name} (as soon as it is loaded). */
    void playSound(String name);

    /** The demonstration (v1 gazeplayEvalTest): pictures and sounds of the game's resources. */
    static EvaluationMedia resources(GameContext context) {
        return new EvaluationMedia() {
            @Override
            public void picture(String name, double width, double height, Consumer<Optional<Image>> then) {
                then.accept(Optional.of(context.assets().image("images/" + name, width, height)));
            }

            @Override
            public void loadSound(String name) {
                // AudioClips are decoded at their first play by the SDK.
            }

            @Override
            public void playSound(String name) {
                context.audio().play("sounds/" + name);
            }
        };
    }

    /**
     * An evaluation of the user ({@code evals/<folder>/images/…} and {@code sounds/…}), read in the background.
     * A file that cannot be read (missing, invalid name, unknown format) leaves an empty picture or no sound.
     */
    static EvaluationMedia userFolder(UserFiles files, String folder) {
        return new EvaluationMedia() {
            // Sounds read (empty when unusable); the names being read are in loading.
            private final Map<String, Optional<UserFiles.UserSound>> sounds = new HashMap<>();
            private final java.util.Set<String> loading = new java.util.HashSet<>();
            // Sound to play as soon as it is read.
            private String waitingSound;

            @Override
            public void picture(String name, double width, double height, Consumer<Optional<Image>> then) {
                try {
                    files.image(folder + "/images/" + name, width, height, then);
                } catch (IllegalArgumentException e) {
                    EvaluationBoard.LOG.log(System.Logger.Level.WARNING, "Unusable picture name in the evaluation: {0}",
                        name);
                    then.accept(Optional.empty());
                }
            }

            @Override
            public void loadSound(String name) {
                waitingSound = null;
                if (sounds.containsKey(name) || loading.contains(name)) {
                    return;
                }
                try {
                    loading.add(name);
                    files.sound(folder + "/sounds/" + name, sound -> {
                        loading.remove(name);
                        sounds.put(name, sound);
                        if (name.equals(waitingSound)) {
                            waitingSound = null;
                            sound.ifPresent(UserFiles.UserSound::play);
                        }
                    });
                } catch (IllegalArgumentException e) {
                    EvaluationBoard.LOG.log(System.Logger.Level.WARNING, "Unusable sound name in the evaluation: {0}",
                        name);
                    loading.remove(name);
                    sounds.put(name, Optional.empty());
                }
            }

            @Override
            public void playSound(String name) {
                loadSound(name);
                if (loading.contains(name)) {
                    waitingSound = name;
                } else {
                    sounds.getOrDefault(name, Optional.empty()).ifPresent(UserFiles.UserSound::play);
                }
            }
        };
    }
}
