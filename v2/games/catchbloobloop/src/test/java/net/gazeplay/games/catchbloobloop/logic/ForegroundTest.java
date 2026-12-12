package net.gazeplay.games.catchbloobloop.logic;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class ForegroundTest {

    @Test
    void elementsStandOnTheBottomInProportionToTheArea() {
        for (List<Foreground.Element> elements : List.of(Foreground.DAY, Foreground.NIGHT)) {
            for (double[] area : new double[][] {{1920, 1080}, {1280, 800}, {1024, 768}}) {
                List<Hideouts.Box> boxes = Foreground.layout(elements, area[0], area[1]);
                assertThat(boxes).hasSameSizeAs(elements);
                for (int i = 0; i < boxes.size(); i++) {
                    Hideouts.Box box = boxes.get(i);
                    Foreground.Element element = elements.get(i);
                    assertThat(box.y() + box.height()).isCloseTo(area[1], within(1e-9));
                    assertThat(box.height()).isCloseTo(element.heightRatio() * area[1], within(1e-9));
                    assertThat(box.width() / box.height()).isCloseTo(element.aspect(), within(1e-9));
                    assertThat(box.x() + box.width() / 2).isCloseTo(element.centreX() * area[0], within(1e-9));
                    assertThat(element.heightRatio()).isBetween(0.2, 0.45);
                }
            }
        }
    }

    @Test
    void theTopRightCornerStaysClearForTheMenu() {
        for (List<Foreground.Element> elements : List.of(Foreground.DAY, Foreground.NIGHT)) {
            Hideouts.Box menu = new Hideouts.Box(1920 - 210, 0, 210, 160);
            assertThat(Foreground.layout(elements, 1920, 1080)).noneMatch(box -> box.intersects(menu));
        }
    }
}
