package net.gazeplay.games.opinions.logic;

import java.util.Objects;
import java.util.function.BiPredicate;
import java.util.function.Supplier;

/**
 * The rule of v1 {@code OpinionsGame}, without JavaFX: each answer (any button) shows another picture, and the
 * round ends after {@value #PICTURES_PER_ROUND} draws.
 *
 * <p>v1 counts <em>draws</em>, not answers: after an answer it counts one, then draws a picture, and counts one
 * more each time the draw gives the picture already shown (v1 loop
 * {@code while (old == current && !updateScore()) current = pickRandomImage()}). With a single picture, the
 * first answer therefore ends the round. When the count reaches {@value #PICTURES_PER_ROUND}, the round ends,
 * the picture stays and the count restarts from 0. Kept as is: the length of a round is part of the game.
 */
public final class OpinionRound {

    /** v1 {@code updateScore}: the round ends when the count reaches 10. */
    public static final int PICTURES_PER_ROUND = 10;

    private int count;

    /** Outcome of an answer: the picture to show next, and whether the round is over. */
    public record Answer<T>(T picture, boolean roundOver) {
        public Answer {
            Objects.requireNonNull(picture, "picture");
        }
    }

    /**
     * Records an answer given while {@code shown} is displayed.
     *
     * @param shown the picture displayed
     * @param draw  draws a random picture (v1 {@code pickRandomImage}); it may return the one shown
     * @param same  whether two pictures are the same file (v1 compared {@code Image.getUrl()})
     */
    public <T> Answer<T> answer(T shown, Supplier<? extends T> draw, BiPredicate<? super T, ? super T> same) {
        T current = shown;
        boolean over = false;
        while (same.test(shown, current)) {
            if (countDraw()) {
                over = true;
                break;
            }
            current = draw.get();
        }
        return new Answer<>(current, over);
    }

    /** Draws counted in the current round (0 to 9). */
    public int draws() {
        return count;
    }

    /** v1 {@code updateScore}: counts one, and returns whether the round ends (the count then restarts). */
    private boolean countDraw() {
        count++;
        if (count == PICTURES_PER_ROUND) {
            count = 0;
            return true;
        }
        return false;
    }
}
