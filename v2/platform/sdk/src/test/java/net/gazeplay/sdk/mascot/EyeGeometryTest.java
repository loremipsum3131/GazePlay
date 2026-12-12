package net.gazeplay.sdk.mascot;

import javafx.geometry.Point2D;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/** The pupils stay inside the whites of the eyes, whatever the target, for every emotion with open eyes. */
class EyeGeometryTest {

    /**
     * Checked independently of {@link EyeGeometry#contains}: points of the pupil and highlight outlines against the
     * inner edge of the thickest outline, for a grid of targets around and inside the mascot and far away.
     */
    @ParameterizedTest
    @EnumSource(Emotion.class)
    void pupilsNeverLeaveTheWhites(Emotion emotion) {
        EmotionModel model = MascotLibrary.model(emotion);
        for (Optional<EyeGeometry> side : java.util.List.of(model.left().geometry(), model.right().geometry())) {
            if (side.isEmpty()) {
                continue;
            }
            EyeGeometry eye = side.get();
            assertInside(eye, Point2D.ZERO, emotion + " at rest");
            for (double x = -2000; x <= 2256; x += 97) {
                for (double y = -2000; y <= 2256; y += 89) {
                    Point2D move = eye.lookAt(128, x, y);
                    assertInside(eye, move, emotion + " looking at " + x + "," + y);
                }
            }
            // Near the mascot and over its face, more finely.
            for (double x = -100; x <= 356; x += 19) {
                for (double y = -100; y <= 356; y += 17) {
                    Point2D move = eye.lookAt(128, x, y);
                    assertInside(eye, move, emotion + " looking at " + x + "," + y);
                }
            }
            // Requests far outside, straight from the caller.
            for (double angle = 0; angle < 360; angle += 7.5) {
                double dx = 500 * Math.cos(Math.toRadians(angle));
                double dy = 500 * Math.sin(Math.toRadians(angle));
                assertInside(eye, eye.clamp(dx, dy), emotion + " clamped at " + angle);
            }
        }
    }

    @ParameterizedTest
    @EnumSource(Emotion.class)
    void farTargetsMoveThePupilsNoticeablyTowardsThem(Emotion emotion) {
        EyeGeometry eye = MascotLibrary.model(emotion).left().geometry().orElse(null);
        if (eye == null || eye.innerRx() - eye.pupilRx() < 4) {
            return; // closed eye, wink, hearts
        }
        Point2D right = eye.lookAt(128, 2000, eye.eyeY());
        Point2D left = eye.lookAt(128, -2000, eye.eyeY());
        assertThat(eye.pupilX() + right.getX()).isGreaterThan(eye.eyeX() + 3);
        assertThat(eye.pupilX() + left.getX()).isLessThan(eye.eyeX() - 3);
    }

    private static void assertInside(EyeGeometry eye, Point2D move, String what) {
        double innerRx = eye.eyeRx() - eye.eyeStroke() * EyeGeometry.MAX_OUTLINE_SCALE / 2;
        double innerRy = eye.eyeRy() - eye.eyeStroke() * EyeGeometry.MAX_OUTLINE_SCALE / 2;
        double worst = 0;
        for (int i = 0; i < 360; i += 3) {
            double cos = Math.cos(Math.toRadians(i));
            double sin = Math.sin(Math.toRadians(i));
            double x = eye.pupilX() + move.getX() + eye.pupilRx() * cos;
            double y = eye.pupilY() + move.getY() + eye.pupilRy() * sin;
            double nx = (x - eye.eyeX()) / innerRx;
            double ny = (y - eye.eyeY()) / innerRy;
            worst = Math.max(worst, nx * nx + ny * ny);
            for (double[] highlight : eye.highlights()) {
                double hx = (highlight[0] + move.getX() + highlight[2] * cos - eye.eyeX()) / innerRx;
                double hy = (highlight[1] + move.getY() + highlight[2] * sin - eye.eyeY()) / innerRy;
                worst = Math.max(worst, hx * hx + hy * hy);
            }
        }
        // 1 is the inner edge of the outline: every point of the pupil and its highlights within it.
        if (worst > 1 + 1e-6) {
            assertThat(worst).as(what).isLessThanOrEqualTo(1 + 1e-6);
        }
    }
}
