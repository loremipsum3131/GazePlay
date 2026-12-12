package net.gazeplay.games.cassebrique.logic;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class BreakoutTest {

    private static final double WIDTH = 1000;
    private static final double HEIGHT = 700;

    @Test
    void theWallsHaveTheV1Bricks() {
        assertThat(new Breakout(Layout.BLOC, WIDTH, HEIGHT).bricks()).hasSize(190);
        assertThat(new Breakout(Layout.SPACE, WIDTH, HEIGHT).bricks()).hasSize(57);
        assertThat(new Breakout(Layout.ARC, WIDTH, HEIGHT).bricks()).hasSize(77);
        assertThat(new Breakout(Layout.SMILEY, WIDTH, HEIGHT).bricks()).hasSize(13);
        Breakout bloc = new Breakout(Layout.BLOC, WIDTH, HEIGHT);
        // 19 columns over the width, 10 rows over 80 % of the height, read column by column.
        Brick second = bloc.bricks().get(1);
        assertThat(second.x()).isZero();
        assertThat(second.y()).isCloseTo(56, within(1e-9));
        assertThat(second.width()).isCloseTo(WIDTH / 19, within(1e-9));
        assertThat(second.colour()).isEqualTo(Brick.Colour.BLUE);
        assertThat(bloc.hardBricks()).isEmpty();
    }

    @ParameterizedTest
    @EnumSource(Layout.class)
    void theBallWaitsOnTheBarAndFollowsIt(Layout layout) {
        Breakout breakout = new Breakout(layout, WIDTH, HEIGHT);
        assertThat(breakout.barX()).isEqualTo(300);
        assertThat(breakout.barY()).isEqualTo(HEIGHT * 0.92 - HEIGHT / 35 / 2);
        assertThat(breakout.barWidth()).isEqualTo(400);
        assertThat(breakout.ballX()).isEqualTo(500);
        assertThat(breakout.ballY()).isEqualTo(HEIGHT * 0.85);
        assertThat(breakout.ballState()).isEqualTo(Breakout.BallState.NEW);

        breakout.lookAt(250, 100);
        for (int i = 0; i < 10; i++) {
            breakout.step();
        }

        assertThat(breakout.barX()).isEqualTo(50);
        assertThat(breakout.ballX()).isEqualTo(250);
        assertThat(breakout.ballY()).isEqualTo(HEIGHT * 0.85);
        assertThat(breakout.ballState()).isEqualTo(Breakout.BallState.WAITING);
    }

    @Test
    void theExactMiddleOfTheAreaIsIgnored() {
        Breakout breakout = new Breakout(Layout.BLOC, WIDTH, HEIGHT);
        breakout.lookAt(100, 350);
        breakout.lookAt(500, 350);
        assertThat(breakout.barX()).isEqualTo(-100);
        breakout.lookAt(500.5, 350);
        assertThat(breakout.barX()).isEqualTo(300.5);
    }

    @Test
    void aServedBallBouncesOnTheBarAndBreaksABrick() {
        Breakout breakout = new Breakout(Layout.BLOC, WIDTH, HEIGHT);
        breakout.serve();
        List<Brick> broken = new ArrayList<>();
        double lowest = 0;
        for (int i = 0; i < 200 && broken.isEmpty(); i++) {
            Breakout.Step step = breakout.step();
            assertThat(breakout.ballState()).isEqualTo(Breakout.BallState.MOVING);
            lowest = Math.max(lowest, breakout.ballY());
            broken.addAll(step.broken());
        }

        // Down to the bar, straight up (the bar did not move), into the bottom row of the middle column.
        assertThat(lowest).isLessThan(breakout.barY());
        assertThat(broken).hasSize(1);
        assertThat(broken.getFirst().x()).isCloseTo(9 * WIDTH / 19, within(1e-9));
        assertThat(broken.getFirst().y()).isCloseTo(9 * 56, within(1e-9));
        assertThat(breakout.bricks()).hasSize(189).doesNotContain(broken.getFirst());
        assertThat(breakout.direction()).isCloseTo(0, within(1e-9));
    }

    @Test
    void aMovingBarBendsTheBounce() {
        Breakout breakout = new Breakout(Layout.BLOC, WIDTH, HEIGHT);
        breakout.serve();
        // Just above the bar, going down, while the bar moves to the left.
        breakout.throwBall(500, breakout.barY() - breakout.ballSize() + 1, 0);
        breakout.lookAt(400, 100);

        breakout.step();

        double d = 100.0 / WIDTH;
        assertThat(breakout.direction()).isCloseTo(Math.PI + Math.cbrt(d), within(1e-9));
    }

    @Test
    void aBallThatFallsWaitsOnTheBarAgain() {
        Breakout breakout = new Breakout(Layout.BLOC, WIDTH, HEIGHT);
        breakout.serve();
        breakout.throwBall(200, HEIGHT, 1);

        Breakout.Step step = breakout.step();

        assertThat(step.fell()).isTrue();
        assertThat(breakout.ballX()).isEqualTo(500);
        assertThat(breakout.ballY()).isEqualTo(HEIGHT * 0.85);
        assertThat(breakout.ballState()).isEqualTo(Breakout.BallState.NEW);
        breakout.step();
        assertThat(breakout.ballY()).isEqualTo(HEIGHT * 0.85);
        assertThat(breakout.ballState()).isEqualTo(Breakout.BallState.WAITING);
    }

    @Test
    void theEdgesSendTheBallBack() {
        Breakout breakout = new Breakout(Layout.SMILEY, WIDTH, HEIGHT);
        breakout.serve();
        breakout.throwBall(WIDTH - 2, 400, 1);
        breakout.step();
        assertThat(breakout.direction()).isEqualTo(-1);

        breakout.throwBall(300, 2, 3);
        breakout.step();
        assertThat(breakout.direction()).isCloseTo(Math.PI - 3, within(1e-9));
    }

    @Test
    void breakingTheLastBrickWins() {
        Breakout breakout = new Breakout(Layout.SMILEY, WIDTH, HEIGHT);
        breakout.serve();
        // From the top row down, each one hit on its top edge, which no other brick touches then.
        List<Brick> bricks = breakout.bricks().stream().sorted(java.util.Comparator.comparingDouble(Brick::y)).toList();
        for (Brick brick : bricks) {
            assertThat(breakout.bricks()).isNotEmpty();
            breakout.throwBall(brick.x() + brick.width() / 2, brick.y() - breakout.ballSize() + 1, 0);
            Breakout.Step step = breakout.step();
            assertThat(step.broken()).containsExactly(brick);
            assertThat(step.won()).isEqualTo(brick.equals(bricks.getLast()));
        }
    }
}
