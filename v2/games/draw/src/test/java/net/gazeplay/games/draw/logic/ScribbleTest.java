package net.gazeplay.games.draw.logic;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ScribbleTest {

    @Test
    void theLinesFollowTheRainbowFromItsSecondColour() {
        Scribble scribble = new Scribble();
        List<String> colours = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            colours.add(scribble.nextColour());
        }
        assertThat(colours).containsExactly("#4B0082", "#0000FF", "#00FF00", "#FFFF00", "#FF7F00", "#FF0000",
            "#9400D3", "#4B0082", "#0000FF");
    }

    @Test
    void oneEyeTrackerMoveInFiveIsDrawn() {
        Scribble scribble = new Scribble();
        List<Boolean> drawn = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            drawn.add(scribble.drawsTrackerMove(10, 10, 300, 200));
        }
        assertThat(drawn).containsExactly(false, false, false, false, true, false, false, false, false, true);
    }

    @Test
    void aMoveAtTheCentreIsIgnoredButCounted() {
        Scribble scribble = new Scribble();
        for (int i = 0; i < 4; i++) {
            assertThat(scribble.drawsTrackerMove(150, 100, 300, 200)).isFalse();
        }
        assertThat(scribble.drawsTrackerMove(150, 100, 300, 200)).isFalse();
        for (int i = 0; i < 4; i++) {
            assertThat(scribble.drawsTrackerMove(150.5, 100, 300, 200)).isFalse();
        }
        // 0.25 squared pixel from the centre: above the v1 threshold of 0.15.
        assertThat(scribble.drawsTrackerMove(150.5, 100, 300, 200)).isTrue();
    }
}
