package net.gazeplay.games.opinions.logic;

import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;

class OpinionRoundTest {

    private static Supplier<String> draws(String... pictures) {
        Deque<String> queue = new ArrayDeque<>(List.of(pictures));
        return () -> {
            assertThat(queue).as("more draws than expected").isNotEmpty();
            return queue.removeFirst();
        };
    }

    private static OpinionRound.Answer<String> answer(OpinionRound round, String shown, Supplier<String> draw) {
        return round.answer(shown, draw, String::equals);
    }

    @Test
    void anAnswerShowsTheNextPictureAndCountsOneDraw() {
        OpinionRound round = new OpinionRound();

        OpinionRound.Answer<String> answer = answer(round, "a", draws("b"));

        assertThat(answer.picture()).isEqualTo("b");
        assertThat(answer.roundOver()).isFalse();
        assertThat(round.draws()).isEqualTo(1);
    }

    @Test
    void drawingThePictureShownCountsOneMoreAndDrawsAgain() {
        OpinionRound round = new OpinionRound();

        OpinionRound.Answer<String> answer = answer(round, "a", draws("a", "a", "c"));

        assertThat(answer.picture()).isEqualTo("c");
        assertThat(round.draws()).isEqualTo(3);
    }

    @Test
    void theRoundEndsAtTheTenthCountedDrawWithThePictureUnchanged() {
        OpinionRound round = new OpinionRound();
        String shown = "p0";
        for (int i = 1; i < OpinionRound.PICTURES_PER_ROUND; i++) {
            OpinionRound.Answer<String> answer = answer(round, shown, draws("p" + i));
            assertThat(answer.roundOver()).isFalse();
            shown = answer.picture();
        }
        assertThat(round.draws()).isEqualTo(9);

        // v1: the tenth count ends the round before any draw.
        OpinionRound.Answer<String> last = answer(round, shown, draws());

        assertThat(last.roundOver()).isTrue();
        assertThat(last.picture()).isEqualTo("p9");
        assertThat(round.draws()).isZero();
    }

    @Test
    void withASinglePictureTheFirstAnswerEndsTheRound() {
        OpinionRound round = new OpinionRound();

        OpinionRound.Answer<String> answer = answer(round, "only", () -> "only");

        assertThat(answer.roundOver()).isTrue();
        assertThat(answer.picture()).isEqualTo("only");
        assertThat(round.draws()).isZero();
    }

    @Test
    void repeatedDrawsShortenTheRound() {
        OpinionRound round = new OpinionRound();
        // 4 counts, then 5 more: 9.
        assertThat(answer(round, "a", draws("a", "a", "a", "b")).roundOver()).isFalse();
        assertThat(answer(round, "b", draws("b", "b", "b", "b", "a")).roundOver()).isFalse();
        assertThat(round.draws()).isEqualTo(9);

        // The next answer reaches 10 at once.
        assertThat(answer(round, "a", draws()).roundOver()).isTrue();
    }

    @Test
    void picturesAreComparedWithTheGivenPredicate() {
        OpinionRound round = new OpinionRound();

        OpinionRound.Answer<String> answer = round.answer("A", draws("a", "b"), String::equalsIgnoreCase);

        assertThat(answer.picture()).isEqualTo("b");
        assertThat(round.draws()).isEqualTo(2);
    }
}
