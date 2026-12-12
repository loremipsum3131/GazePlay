package net.gazeplay.games.catchbloobloop.logic;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.function.DoubleUnaryOperator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class EasingTest {

    private static final List<DoubleUnaryOperator> ALL = List.of(Easing::easeOutCubic, Easing::easeOutQuint,
        Easing::easeInOutCubic, Easing::backIn, Easing::backOut, Easing::elasticOut, Easing::bounceOut,
        Easing::smooth);

    private static double max(DoubleUnaryOperator curve) {
        double max = Double.NEGATIVE_INFINITY;
        for (double t = 0; t <= 1; t += 0.001) {
            max = Math.max(max, curve.applyAsDouble(t));
        }
        return max;
    }

    private static double min(DoubleUnaryOperator curve) {
        double min = Double.POSITIVE_INFINITY;
        for (double t = 0; t <= 1; t += 0.001) {
            min = Math.min(min, curve.applyAsDouble(t));
        }
        return min;
    }

    private static boolean monotonic(DoubleUnaryOperator curve) {
        double last = curve.applyAsDouble(0);
        for (double t = 0.001; t <= 1; t += 0.001) {
            double value = curve.applyAsDouble(t);
            if (value < last - 1e-12) {
                return false;
            }
            last = value;
        }
        return true;
    }

    @Test
    void everyCurveStartsAt0AndEndsAt1() {
        for (DoubleUnaryOperator curve : ALL) {
            assertThat(curve.applyAsDouble(0)).isCloseTo(0, within(1e-9));
            assertThat(curve.applyAsDouble(1)).isCloseTo(1, within(1e-9));
        }
    }

    @Test
    void easeOutCurvesAndSmoothNeverOvershootAndNeverGoBack() {
        for (DoubleUnaryOperator curve : List.<DoubleUnaryOperator>of(Easing::easeOutCubic, Easing::easeOutQuint,
            Easing::easeInOutCubic, Easing::smooth)) {
            assertThat(monotonic(curve)).isTrue();
            assertThat(max(curve)).isLessThanOrEqualTo(1 + 1e-12);
        }
        // Fast start: the quintic is ahead of the cubic.
        assertThat(Easing.easeOutQuint(0.2)).isGreaterThan(Easing.easeOutCubic(0.2)).isGreaterThan(0.2);
    }

    @Test
    void backOutOvershootsByAboutTenPercentAndBackInAnticipates() {
        assertThat(max(Easing::backOut)).isBetween(1.08, 1.12);
        assertThat(min(Easing::backIn)).isBetween(-0.12, -0.08);
    }

    @Test
    void elasticOutOvershootsThenSettlesInDampedBounces() {
        assertThat(max(Easing::elasticOut)).isBetween(1.1, 1.5);
        int crossings = 0;
        boolean above = false;
        for (double t = 0.01; t <= 1; t += 0.001) {
            boolean now = Easing.elasticOut(t) > 1;
            if (now != above) {
                crossings++;
                above = now;
            }
        }
        assertThat(crossings).as("two or three bounces around the end").isBetween(3, 7);
        assertThat(Math.abs(Easing.elasticOut(0.9) - 1)).isLessThan(0.02);
    }

    @Test
    void bounceOutBouncesBelowTheEndNeverPastIt() {
        assertThat(max(Easing::bounceOut)).isLessThanOrEqualTo(1 + 1e-9);
        assertThat(monotonic(Easing::bounceOut)).as("it falls back between bounces").isFalse();
    }

    @Test
    void dampedOscillationStartsAndEndsAtRestAndDecays() {
        assertThat(Easing.damped(0, 3, 1, 1)).isZero();
        assertThat(Easing.damped(1, 3, 1, 1)).isZero();
        double early = 0;
        double late = 0;
        for (double t = 0; t < 1; t += 0.001) {
            double value = Math.abs(Easing.damped(t, 3, 2, 1));
            assertThat(value).isLessThanOrEqualTo(1);
            if (t < 0.4) {
                early = Math.max(early, value);
            } else if (t > 0.6) {
                late = Math.max(late, value);
            }
        }
        assertThat(late).isLessThan(early);
    }
}
