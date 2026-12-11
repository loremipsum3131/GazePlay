package net.gazeplay.games.whereisit.logic;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * One round: the pictures of the cards (row by row), the card to find, the question and its spoken version.
 *
 * @param winner      index of the card to find in {@code pictures}
 * @param pictures    asset path of each card's picture
 * @param questionKey translation key of the question
 * @param sound       asset path of the spoken question (v1: only in French, English and Chinese)
 */
public record Round(int winner, List<String> pictures, String questionKey, Optional<String> sound) {

    public Round {
        pictures = List.copyOf(pictures);
        Objects.requireNonNull(questionKey, "questionKey");
        Objects.requireNonNull(sound, "sound");
        if (winner < 0 || winner >= pictures.size()) {
            throw new IllegalArgumentException("Winner " + winner + " out of " + pictures.size() + " cards");
        }
    }
}
