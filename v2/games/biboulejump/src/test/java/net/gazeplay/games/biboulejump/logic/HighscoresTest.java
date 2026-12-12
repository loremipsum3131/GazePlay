package net.gazeplay.games.biboulejump.logic;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class HighscoresTest {

    @Test
    void readsTheV1Format() {
        assertThat(Highscores.parse("10:25:31:").scores()).containsExactly(10, 25, 31);
        assertThat(Highscores.parse("").scores()).isEmpty();
        assertThat(Highscores.parse("7").scores()).containsExactly(7);
    }

    @Test
    void readsLikeTheV1ScannerUpToTheFirstPieceThatIsNotANumber() {
        assertThat(Highscores.parse("10:x:31:").scores()).containsExactly(10);
        assertThat(Highscores.parse("10:25:\n").scores()).containsExactly(10, 25);
        assertThat(Highscores.parse("10::31:").scores()).containsExactly(10);
        assertThat(Highscores.parse(":10:").scores()).containsExactly(10);
        assertThat(Highscores.parse("99999999999:").scores()).isEmpty();
        assertThat(Highscores.parse("garbage").scores()).isEmpty();
    }

    @Test
    void keepsTheThreeBestInAscendingOrder() {
        Highscores scores = Highscores.parse("10:25:31:").record(20);
        assertThat(scores.scores()).containsExactly(20, 25, 31);
        assertThat(scores.format()).isEqualTo("20:25:31:");
        assertThat(scores.best()).isEqualTo(31);
        assertThat(scores.record(5).scores()).containsExactly(20, 25, 31);
        assertThat(scores.record(40).best()).isEqualTo(40);
    }

    @Test
    void theFirstScoreIsTheBest() {
        Highscores scores = Highscores.empty().record(0);
        assertThat(scores.format()).isEqualTo("0:");
        assertThat(scores.best()).isZero();
        assertThat(Highscores.empty().best()).isZero();
    }

    @Test
    void aFileOfMoreThanThreeScoresIsCutAtTheNextGame() {
        assertThat(Highscores.parse("1:2:3:4:5:").record(0).scores()).containsExactly(3, 4, 5);
    }
}
