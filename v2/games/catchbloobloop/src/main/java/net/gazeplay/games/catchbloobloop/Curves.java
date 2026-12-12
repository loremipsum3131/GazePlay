package net.gazeplay.games.catchbloobloop;

import javafx.animation.Interpolator;
import net.gazeplay.games.catchbloobloop.logic.Easing;

import java.util.function.DoubleUnaryOperator;

/**
 * The cartoon {@link Easing} curves as JavaFX interpolators. With reduced motion, every curve is the soft
 * {@link Easing#smooth} one: no anticipation, no overshoot, no bounce.
 */
final class Curves {

    private final boolean reducedMotion;

    Curves(boolean reducedMotion) {
        this.reducedMotion = reducedMotion;
    }

    Interpolator outCubic() {
        return of(Easing::easeOutCubic);
    }

    Interpolator outQuint() {
        return of(Easing::easeOutQuint);
    }

    Interpolator backIn() {
        return of(Easing::backIn);
    }

    Interpolator backOut() {
        return of(Easing::backOut);
    }

    Interpolator elasticOut() {
        return of(Easing::elasticOut);
    }

    Interpolator smooth() {
        return of(Easing::smooth);
    }

    private Interpolator of(DoubleUnaryOperator curve) {
        DoubleUnaryOperator used = reducedMotion ? Easing::smooth : curve;
        return new Interpolator() {
            @Override
            protected double curve(double t) {
                return used.applyAsDouble(t);
            }
        };
    }
}
