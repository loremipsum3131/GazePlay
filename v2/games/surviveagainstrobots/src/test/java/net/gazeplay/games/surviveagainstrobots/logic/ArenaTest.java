package net.gazeplay.games.surviveagainstrobots.logic;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class ArenaTest {

    private static final long FRAME = 16_666_667L;

    private long frame;

    private static Arena keyboard(boolean automatic, Arena.Difficulty difficulty) {
        return new Arena(1280, 800, false, automatic, difficulty, new SplittableRandom(3));
    }

    private static Arena pointer(double width, double height) {
        return new Arena(width, height, true, false, Arena.Difficulty.EASY, new SplittableRandom(3));
    }

    private int frames(Arena arena, int count) {
        int goals = 0;
        for (int i = 0; i < count; i++) {
            frame++;
            goals += arena.frame(frame * FRAME);
        }
        return goals;
    }

    @Test
    void theV1Arena() {
        Arena arena = keyboard(false, Arena.Difficulty.EASY);
        assertThat(arena.player().x()).isEqualTo(500);
        assertThat(arena.player().y()).isEqualTo(500);
        assertThat(arena.player().width()).isEqualTo(100);
        assertThat(arena.player().height()).isEqualTo(85);
        assertThat(arena.player().picture()).isBetween(0, 3);
        assertThat(arena.walls()).hasSize(4);
        assertThat(arena.score()).isEmpty();
        frames(arena, 9);
        assertThat(arena.score()).isEmpty();
        frames(arena, 1);
        assertThat(arena.score()).isEqualTo("0");
    }

    @Test
    void theArrowKeysAccelerateThePlayer() {
        Arena arena = keyboard(false, Arena.Difficulty.EASY);
        arena.keyPressed(Dir.RIGHT);
        frames(arena, 3);
        assertThat(arena.player().x()).isEqualTo(503);
        arena.keyReleased(Dir.RIGHT);
        frames(arena, 3);
        assertThat(arena.player().x()).isEqualTo(503);

        arena.keyPressed(Dir.LEFT);
        arena.keyPressed(Dir.DOWN);
        frames(arena, 1);
        double diagonal = 8 / Math.sqrt(2);
        assertThat(arena.player().x()).isCloseTo(503 - diagonal, within(1e-9));
        assertThat(arena.player().y()).isCloseTo(500 + diagonal, within(1e-9));
        // Releasing the opposite key does not stop the player.
        arena.keyReleased(Dir.RIGHT);
        frames(arena, 1);
        assertThat(arena.player().x()).isCloseTo(503 - 2 * diagonal, within(1e-9));
    }

    @Test
    void thePlayerShootsEveryThirtyFramesTheWayItGoes() {
        Arena arena = keyboard(false, Arena.Difficulty.EASY);
        frames(arena, 5);
        assertThat(arena.bullets()).isEmpty();

        arena.keyPressed(Dir.UP);
        List<Integer> shots = new ArrayList<>();
        for (int i = 0; i < 61; i++) {
            List<Bullet> previous = List.copyOf(arena.bullets());
            frames(arena, 1);
            if (arena.bullets().stream().anyMatch(bullet -> !previous.contains(bullet))) {
                shots.add(i);
            }
        }
        // The counter ran without shooting: the next multiple of 30 frames.
        assertThat(shots).hasSize(2);
        assertThat(shots.get(1) - shots.get(0)).isEqualTo(30);
    }

    @Test
    void aBulletStepsEverySixteenMillisecondsAndKillsARobot() {
        Arena arena = keyboard(false, Arena.Difficulty.EASY);
        Robot robot = arena.addRobot(760, 490, false);
        arena.keyPressed(Dir.RIGHT);
        frames(arena, 1);
        Bullet bullet = arena.bullets().getFirst();
        assertThat(bullet.x()).isEqualTo(600.5);
        assertThat(bullet.y()).isEqualTo(542.5);
        arena.keyReleased(Dir.RIGHT);
        frames(arena, 1);
        assertThat(bullet.x()).isCloseTo(600.5 + 14.4, within(1e-9));

        int goals = frames(arena, 20);

        assertThat(robot.onBoard()).isFalse();
        assertThat(bullet.onBoard()).isFalse();
        assertThat(arena.robots()).doesNotContain(robot);
        assertThat(goals).isEqualTo(6);
        assertThat(arena.flashes()).singleElement().satisfies(flash -> assertThat(flash.player()).isFalse());
    }

    @Test
    void aRobotThatTouchesThePlayerEndsTheGame() {
        Arena arena = keyboard(false, Arena.Difficulty.EASY);
        Robot robot = arena.addRobot(602, 500, false);
        robot.horizontal = Dir.LEFT;

        frames(arena, 1);

        assertThat(arena.player().onBoard()).isFalse();
        assertThat(arena.flashes()).anySatisfy(flash -> assertThat(flash.player()).isTrue());
        frames(arena, 60);
        assertThat(arena.over()).isFalse();
        frames(arena, 1);
        assertThat(arena.over()).isTrue();
        assertThat(frames(arena, 200)).isZero();
    }

    @Test
    void aRobotAppearsEachSecondUpToOneThenAGoalEveryThreeSeconds() {
        Arena arena = keyboard(false, Arena.Difficulty.EASY);
        frames(arena, 59);
        assertThat(arena.robots()).isEmpty();
        frames(arena, 1);
        assertThat(arena.robots()).singleElement().satisfies(robot -> {
            assertThat(robot.shooter()).isFalse();
            assertThat(robot.speed()).isEqualTo(3);
            // Away from the player.
            assertThat(robot.overlaps(300, 300, 600, 600)).isFalse();
        });
        assertThat(frames(arena, 119)).isZero();
        assertThat(frames(arena, 1)).isEqualTo(1);
        assertThat(arena.robots()).hasSize(1);
    }

    @Test
    void aShooterRobotShootsAtThePlayerEverySeventyTwoFrames() {
        Arena arena = keyboard(false, Arena.Difficulty.EASY);
        arena.addRobot(1000, 200, true);
        frames(arena, 71);
        assertThat(arena.bullets()).isEmpty();
        frames(arena, 1);
        assertThat(arena.bullets()).singleElement().satisfies(bullet -> assertThat(bullet.fromPlayer()).isFalse());
    }

    @Test
    void thePointerPlayerFollowsThePointAndShootsAtIt() {
        Arena arena = pointer(1280, 800);
        arena.pointAt(550 + 300, 542.5 + 400);
        frames(arena, 1);
        assertThat(arena.player().x()).isCloseTo(503, within(1e-9));
        assertThat(arena.player().y()).isCloseTo(504, within(1e-9));
        assertThat(arena.bullets()).singleElement().satisfies(bullet -> assertThat(bullet.fromPlayer()).isTrue());
        assertThat(arena.raises()).isEqualTo(1);
    }

    @Test
    void theAutomaticPlayerShootsAtTheNearestRobot() {
        Arena arena = keyboard(true, Arena.Difficulty.EASY);
        frames(arena, 1);
        assertThat(arena.bullets()).isEmpty();
        arena.addRobot(1150, 680, false);
        Robot near = arena.addRobot(800, 100, false);
        frames(arena, 29);
        assertThat(arena.bullets()).isEmpty();
        frames(arena, 1);
        Bullet bullet = arena.bullets().getFirst();
        frames(arena, 1);
        // Towards the top-left corner of the nearest robot (v1).
        double angle = Math.atan2(near.y() - 547.5, near.x() - 555);
        assertThat(Math.atan2(bullet.stepY(), bullet.stepX())).isCloseTo(angle, within(0.1));
    }

    @Test
    void aBonusPickedUpLastsEightSecondsWithACountdown() {
        Arena arena = pointer(4000, 3000);
        Bonus bonus = arena.addBonus(610, 500, Bonus.Kind.FIRERATE);
        arena.pointAt(3000, 542.5);
        for (int i = 0; i < 20 && !bonus.picked(); i++) {
            frames(arena, 1);
        }
        assertThat(bonus.picked()).isTrue();
        assertThat(bonus.onBoard()).isFalse();
        assertThat(arena.player().fireRate()).isEqualTo(0.25);
        assertThat(bonus.hud()).isTrue();
        assertThat(bonus.hudText()).isEmpty();
        List<String> countdown = new ArrayList<>();
        for (int i = 0; i < 600 && !bonus.stopped(); i++) {
            frames(arena, 1);
            if (bonus.hud() && !bonus.hudText().isEmpty() && !countdown.contains(bonus.hudText())) {
                countdown.add(bonus.hudText());
            }
        }
        assertThat(countdown).containsExactly("7", "6", "5", "4", "3", "2", "1");
        assertThat(bonus.hud()).isFalse();
        assertThat(arena.player().fireRate()).isEqualTo(0.5);
        assertThat(arena.activeBonuses()).doesNotContain(bonus);
    }

    @Test
    void theSlowBonusHalvesTheRobotsAndTheShieldProtects() {
        Arena arena = keyboard(false, Arena.Difficulty.EASY);
        Robot robot = arena.addRobot(1000, 600, false);
        Bonus slow = arena.addBonus(200, 200, Bonus.Kind.SLOW);
        Bonus shield = arena.addBonus(200, 400, Bonus.Kind.SHIELD);
        slow.picked = true;
        shield.picked = true;
        frames(arena, 1);
        assertThat(robot.speed()).isEqualTo(1.5);
        assertThat(arena.shield()).isTrue();

        Robot touching = arena.addRobot(602, 500, false);
        touching.horizontal = Dir.LEFT;
        frames(arena, 1);
        assertThat(arena.player().onBoard()).isTrue();

        frames(arena, 8 * 60);
        assertThat(arena.shield()).isFalse();
        assertThat(robot.speed()).isEqualTo(3);
    }

    @Test
    void anUnpickedBonusBlinksThenGoes() {
        Arena arena = keyboard(false, Arena.Difficulty.EASY);
        Bonus bonus = arena.addBonus(200, 200, Bonus.Kind.SHIELD);
        frames(arena, 4 * 60 + 1);
        assertThat(bonus.shown()).isTrue();
        int hidden = 0;
        for (int i = 0; i < 4 * 60 && bonus.onBoard(); i++) {
            frames(arena, 1);
            hidden += bonus.shown() ? 0 : 1;
        }
        assertThat(hidden).isPositive();
        assertThat(bonus.onBoard()).isFalse();
        assertThat(bonus.hud()).isFalse();
        assertThat(arena.bonuses()).isEmpty();
    }
}
