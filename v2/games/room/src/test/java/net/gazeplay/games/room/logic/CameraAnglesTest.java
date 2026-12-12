package net.gazeplay.games.room.logic;

import net.gazeplay.games.room.logic.CameraAngles.Arrow;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class CameraAnglesTest {

    @Test
    void northAndSouthTiltTheViewUpToFifteenDegrees() {
        CameraAngles angles = new CameraAngles();
        for (int i = 0; i < 1000; i++) {
            angles.move(Arrow.NORTH, CameraAngles.POINTER_STEP);
        }
        // v1: a step is added while the pitch is below 15, so it stops at the first value >= 15.
        assertThat(angles.pitch()).isCloseTo(15, within(1e-9));
        for (int i = 0; i < 1000; i++) {
            angles.move(Arrow.SOUTH, CameraAngles.EYE_TRACKER_STEP);
        }
        assertThat(angles.pitch()).isLessThanOrEqualTo(-15).isGreaterThan(-15.1);
        assertThat(angles.yaw()).isZero();
    }

    @Test
    void westAndEastTurnFreelyModulo360() {
        CameraAngles angles = new CameraAngles();
        angles.move(Arrow.EAST, CameraAngles.POINTER_STEP);
        assertThat(angles.yaw()).isEqualTo(0.25);
        angles.move(Arrow.WEST, CameraAngles.EYE_TRACKER_STEP);
        angles.move(Arrow.WEST, CameraAngles.EYE_TRACKER_STEP);
        assertThat(angles.yaw()).isCloseTo(0.05, within(1e-9));
        for (int i = 0; i < 1500; i++) {
            angles.move(Arrow.EAST, CameraAngles.POINTER_STEP);
        }
        // 375.05 degrees in all, reduced modulo 360 before each step as in v1.
        assertThat(angles.yaw()).isCloseTo(15.05, within(1e-6));
        assertThat(angles.pitch()).isZero();
    }

    @Test
    void theV1StepsDependOnTheChannel() {
        assertThat(CameraAngles.POINTER_STEP).isEqualTo(0.25);
        assertThat(CameraAngles.EYE_TRACKER_STEP).isEqualTo(0.1);
    }
}
