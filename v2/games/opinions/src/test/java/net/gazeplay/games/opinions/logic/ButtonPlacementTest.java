package net.gazeplay.games.opinions.logic;

import net.gazeplay.games.opinions.OpinionsVariant;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Positions of v1 {@code OpinionsGame.launch} for a 2000 x 1000 game area. */
class ButtonPlacementTest {

    private static final double W = 2000;
    private static final double H = 1000;

    @Test
    void opinionsPutsThumbUpLeftThumbDownRightAndNoOpinionAtTheTop() {
        assertThat(ButtonPlacement.of(OpinionsVariant.OPINIONS, W, H)).containsExactly(
            new ButtonPlacement(ButtonPlacement.THUMB_UP, 0, 400),
            new ButtonPlacement(ButtonPlacement.THUMB_DOWN, 1800, 400),
            new ButtonPlacement(ButtonPlacement.NO_OPINION, 900, 0));
    }

    @Test
    void yesNoVariants() {
        assertThat(ButtonPlacement.of(OpinionsVariant.ONHB, W, H)).containsExactly(
            new ButtonPlacement(ButtonPlacement.YES, 900, 0), new ButtonPlacement(ButtonPlacement.NO, 900, 800));
        assertThat(ButtonPlacement.of(OpinionsVariant.ONBH, W, H)).containsExactly(
            new ButtonPlacement(ButtonPlacement.YES, 900, 800), new ButtonPlacement(ButtonPlacement.NO, 900, 0));
        assertThat(ButtonPlacement.of(OpinionsVariant.ONGD, W, H)).containsExactly(
            new ButtonPlacement(ButtonPlacement.YES, 0, 400), new ButtonPlacement(ButtonPlacement.NO, 1800, 400));
        assertThat(ButtonPlacement.of(OpinionsVariant.ONDG, W, H)).containsExactly(
            new ButtonPlacement(ButtonPlacement.YES, 1800, 400), new ButtonPlacement(ButtonPlacement.NO, 0, 400));
    }

    @Test
    void picturesTakeATenthOfTheWidthAndAFifthOfTheHeight() {
        assertThat(ButtonPlacement.pictureWidth(W)).isEqualTo(200);
        assertThat(ButtonPlacement.pictureHeight(H)).isEqualTo(200);
    }
}
