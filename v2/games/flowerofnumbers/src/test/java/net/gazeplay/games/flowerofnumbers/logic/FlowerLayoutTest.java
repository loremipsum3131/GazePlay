package net.gazeplay.games.flowerofnumbers.logic;

import net.gazeplay.games.flowerofnumbers.logic.FlowerLayout.Source;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.List;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

class FlowerLayoutTest {

    @Test
    void offersTheV1ObjectsInTheV1Order() {
        assertThat(FlowerLayout.sources()).hasSize(44);
        assertThat(values(Petal.DIGITS)).containsExactly(1, 2, 6, 3, 7, 4, 8, 5, 9);
        assertThat(values(Petal.WORDS)).containsExactlyInAnyOrderElementsOf(IntStream.rangeClosed(1, 20).boxed().toList());
        assertThat(values(Petal.WORDS)).startsWith(1, 11, 2, 12);
        assertThat(values(Petal.FINGERS)).containsExactly(1, 2, 3, 4, 5);
        assertThat(values(Petal.DICE)).containsExactly(1, 4, 2, 5, 3, 6);
        assertThat(values(Petal.MONEY)).containsExactly(1, 2, 5, 10);
        // Drawing order: petal by petal, as v1 Petal.getTotalNumberOfObjectsBeforePetal expects.
        assertThat(FlowerLayout.sources().stream().map(Source::petal).toList())
            .isSortedAccordingTo(Enum::compareTo);
    }

    @ParameterizedTest
    @EnumSource(Petal.class)
    void eachPetalOffersItsNumberOfObjects(Petal petal) {
        assertThat(FlowerLayout.sources(petal)).hasSize(petal.numberOfObjects());
    }

    @Test
    void placesTheObjectsAsV1() {
        Source nine = FlowerLayout.sources(Petal.DIGITS).get(8);
        assertThat(nine.value()).isEqualTo(9);
        assertThat(nine.x()).isCloseTo(0.94, within(1e-9));
        assertThat(nine.y()).isEqualTo(0.23);
        assertThat(nine.size()).isEqualTo(0.035);

        Source twenty = FlowerLayout.sources(Petal.WORDS).get(19);
        assertThat(twenty.value()).isEqualTo(20);
        assertThat(twenty.x()).isEqualTo(0.16);
        assertThat(twenty.y()).isCloseTo(0.51, within(1e-9));

        Source ten = FlowerLayout.sources(Petal.MONEY).get(3);
        assertThat(ten).isEqualTo(new Source(Petal.MONEY, 10, 0.085, 0.92, 0.54));
        assertThat(ten.picture()).contains("images/money/money10.png");
        assertThat(FlowerLayout.sources(Petal.DICE).get(0).picture()).contains("images/dice/die1.png");
        assertThat(FlowerLayout.sources(Petal.FINGERS).get(4).picture()).contains("images/fingers/fingers5.png");
        assertThat(FlowerLayout.sources(Petal.WORDS).get(0).picture()).isEmpty();
    }

    @Test
    void sendsTheObjectsToTheV1Cells() {
        assertThat(FlowerLayout.cell(Petal.DIGITS, 0)).isEqualTo(new FlowerLayout.Point(0.47, 0.11));
        assertThat(FlowerLayout.cell(Petal.WORDS, 0)).isEqualTo(new FlowerLayout.Point(0.34, 0.40));
        assertThat(FlowerLayout.cell(Petal.FINGERS, 3)).isEqualTo(new FlowerLayout.Point(0.42, 0.83));
        assertThat(FlowerLayout.cell(Petal.DICE, 2)).isEqualTo(new FlowerLayout.Point(0.575, 0.83));
        assertThat(FlowerLayout.cell(Petal.MONEY, 1)).isEqualTo(new FlowerLayout.Point(0.70, 0.33));
        assertThatThrownBy(() -> FlowerLayout.cell(Petal.WORDS, 1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> FlowerLayout.cell(Petal.DIGITS, 4)).isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @EnumSource(Petal.class)
    void everyPistilCanBeMadeOnEveryPetal(Petal petal) {
        for (int pistil = 1; pistil <= Flower.NUMBER_LIMIT; pistil++) {
            List<Integer> values = Making.values(petal, pistil);
            assertThat(values.stream().mapToInt(Integer::intValue).sum()).isEqualTo(pistil);
            assertThat(values).hasSizeLessThanOrEqualTo(petal.capacity());
        }
    }

    private static List<Integer> values(Petal petal) {
        return FlowerLayout.sources(petal).stream().map(Source::value).toList();
    }
}
