package net.gazeplay.games.catchbloobloop;

import javafx.geometry.Bounds;
import javafx.scene.Group;
import net.gazeplay.games.catchbloobloop.logic.Foreground;
import net.gazeplay.sdk.testkit.FxToolkit;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/** The vector foreground elements fill their design box exactly (their opaque box) and are barely reshaped. */
@Tag("fx")
class ForegroundArtTest {

    @Test
    void everyDrawingFillsItsBoxWithItsOwnProportions() {
        List<String> reshaped = new ArrayList<>();
        List<Foreground.Element> all = new ArrayList<>(Foreground.DAY);
        all.addAll(Foreground.NIGHT);
        for (Foreground.Element element : all) {
            double[] measures = FxToolkit.call(() -> {
                Group drawing = ForegroundArt.draw(element);
                Group plain = (Group) drawing.getChildrenUnmodifiable().getFirst();
                Bounds bounds = drawing.localToParent(plain.getBoundsInParent());
                return new double[] {bounds.getMinX(), bounds.getMinY(), bounds.getWidth(), bounds.getHeight(),
                    (double) drawing.getProperties().get(ForegroundArt.NATURAL_ASPECT_KEY),
                    drawing.isMouseTransparent() ? 1 : 0};
            });
            double width = element.aspect() * ForegroundArt.DESIGN_HEIGHT;
            // The glows of the night elements spread a little beyond the box.
            assertThat(measures[0]).as(element.id()).isCloseTo(0, within(70.0));
            assertThat(measures[2]).as(element.id()).isCloseTo(width, within(140.0));
            assertThat(measures[3]).as(element.id()).isCloseTo(ForegroundArt.DESIGN_HEIGHT, within(140.0));
            if (Math.abs(measures[4] - element.aspect()) > element.aspect() * 0.05) {
                reshaped.add(element.id() + " drawn " + measures[4] + ", box " + element.aspect());
            }
            assertThat(measures[5]).isEqualTo(1);
        }
        assertThat(reshaped).as("natural proportions within 5 % of the box").isEmpty();
    }
}
