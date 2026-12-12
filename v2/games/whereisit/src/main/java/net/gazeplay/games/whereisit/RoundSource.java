package net.gazeplay.games.whereisit;

import javafx.scene.image.Image;
import net.gazeplay.games.whereisit.logic.CardGrid;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;

/** Where the rounds of a {@link WhereIsItBoard} come from: the game's resources, or the caregiver's folder. */
interface RoundSource {

    /**
     * Prepares a round of {@code grid.cards()} cards and hands it to {@code ready} on the JavaFX thread (at once or
     * later, unless the game has ended): empty when no round can be played.
     *
     * @param level level of the dynamic variant (v1 chi-squared test), ignored by the others
     */
    void prepare(CardGrid grid, int level, Consumer<Optional<Prepared>> ready);

    /**
     * A round ready to be shown.
     *
     * @param winner     index of the card to find
     * @param pictures   picture of each card, row by row; null when it could not be read (an empty card, as v1
     *                   showed an unreadable picture)
     * @param question   the question, in the player's language
     * @param sound      plays the spoken question, if there is one
     * @param pictograms pictures shown under the question while it is in the middle (v1 customized game only)
     */
    record Prepared(int winner, List<Image> pictures, String question, Optional<Runnable> sound,
                    List<Image> pictograms) {

        public Prepared {
            pictures = Collections.unmodifiableList(new ArrayList<>(pictures));
            pictograms = List.copyOf(pictograms);
            Objects.requireNonNull(question, "question");
            Objects.requireNonNull(sound, "sound");
            if (winner < 0 || winner >= pictures.size()) {
                throw new IllegalArgumentException("Winner " + winner + " out of " + pictures.size() + " cards");
            }
        }
    }
}
