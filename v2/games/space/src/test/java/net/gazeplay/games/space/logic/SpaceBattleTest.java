package net.gazeplay.games.space.logic;

import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.function.IntUnaryOperator;
import java.util.random.RandomGenerator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class SpaceBattleTest {

    private static final double W = 1280;
    private static final double H = 800;
    private static final long FRAME = 16;

    /**
     * Random numbers of a test: the aliens' positions and pictures from a queue, then {@code later} for every other
     * draw (0 by default: no shot, since enemies fire on 1).
     */
    private static final class Script implements RandomGenerator {
        final Deque<Integer> spawn = new ArrayDeque<>();
        IntUnaryOperator later = bound -> 0;

        @Override
        public long nextLong() {
            return 0;
        }

        @Override
        public int nextInt(int bound) {
            Integer next = spawn.poll();
            return next != null ? next : later.applyAsInt(bound);
        }

        @Override
        public boolean nextBoolean() {
            return true;
        }

        /** Ten aliens: the first at ({@code x}, {@code y}), the others in the top left corner. */
        Script aliens(int x, int y) {
            spawn.add(x);
            spawn.add(y);
            spawn.add(0);
            for (int i = 1; i < 10; i++) {
                spawn.add(0);
                spawn.add(0);
                spawn.add(0);
            }
            return this;
        }
    }

    private static SpaceBattle battle(Script script, long shotMillis) {
        SpaceBattle battle = new SpaceBattle(W, H, shotMillis, 1, script);
        battle.start(SpaceBattle.Ship.SPACESHIP, 0);
        return battle;
    }

    /** Runs frames every 16 ms from {@code from} to {@code to}; returns the time after the last frame. */
    private static long run(SpaceBattle battle, long from, long to) {
        long t = from;
        for (; t <= to; t += FRAME) {
            battle.frame(t);
        }
        return t;
    }

    @Test
    void tenAliensComeInTheTopQuarter() {
        SpaceBattle battle = new SpaceBattle(W, H, 500, 1, new java.util.Random(1));
        battle.start(SpaceBattle.Ship.SPACESHIP3, 0);
        assertThat(battle.aliens()).hasSize(10);
        assertThat(battle.aliens()).allSatisfy(alien -> {
            assertThat(alien.baseY()).isBetween(0.0, H / 4);
            assertThat(alien.width()).isEqualTo(W / 20);
        });
        assertThat(battle.shipX()).isEqualTo(W / 2);
        assertThat(battle.shipY()).isEqualTo(6 * H / 7);
    }

    @Test
    void theSpaceshipGoesTowardsTheGazeAtV1Speed() {
        SpaceBattle battle = battle(new Script().aliens(0, 0), 500);
        battle.lookAt(W / 2 + W / 16 + 100);
        battle.frame(0);
        battle.frame(10);
        // floor(100) = 100: direction exactly 1.
        assertThat(battle.shipX()).isCloseTo(W / 2 + 7, within(1e-9));
        // Within 5 px: it stops.
        SpaceBattle still = battle(new Script().aliens(0, 0), 500);
        still.lookAt(W / 2 + W / 16 + 5);
        still.frame(0);
        still.frame(100);
        assertThat(still.shipX()).isEqualTo(W / 2);
    }

    @Test
    void aSlowerAnimationSpeedSlowsTheSpaceshipButAFasterOneDoesNotSpeedItUp() {
        SpaceBattle slow = new SpaceBattle(W, H, 500, 0.5, new Script().aliens(0, 0));
        slow.start(SpaceBattle.Ship.SPACESHIP, 0);
        slow.lookAt(0);
        slow.frame(0);
        slow.frame(10);
        assertThat(slow.shipX()).isCloseTo(W / 2 - 3.5, within(1e-9));
        SpaceBattle fast = new SpaceBattle(W, H, 500, 2, new Script().aliens(0, 0));
        fast.start(SpaceBattle.Ship.SPACESHIP, 0);
        fast.lookAt(0);
        fast.frame(0);
        fast.frame(10);
        assertThat(fast.shipX()).isCloseTo(W / 2 - 7, within(1e-9));
    }

    @Test
    void theSpaceshipFiresEveryHalfSecondAndItsShotsCrossTheScreenInTheVariantTime() {
        SpaceBattle battle = battle(new Script().aliens(0, 0), 2000);
        battle.lookAt(W / 2 + W / 16);
        run(battle, 0, 1200);
        assertThat(battle.flyingShots().stream().filter(Shot::isFromSpaceship)).hasSize(3);
        Shot first = battle.flyingShots().get(0);
        assertThat(first.translateY(1000)).isCloseTo(-H / 2, within(1e-9));
        assertThat(first.finished(2000)).isTrue();
    }

    @Test
    void aShotDestroysTheAlienItTouchesThenGoesOnInvisibleAndDestroysTheNextOne() {
        // Two aliens on the right, static for 2 s (they start at their right limit), one above the other.
        Script script = new Script();
        script.spawn.addAll(java.util.List.of(1000, 100, 0, 1000, 0, 1));
        for (int i = 2; i < 10; i++) {
            script.spawn.addAll(java.util.List.of(0, 0, 0));
        }
        SpaceBattle battle = battle(script, 500);
        battle.lookAt(1032);
        long t = run(battle, 0, 460);
        assertThat(battle.shipX() + W / 16).isCloseTo(1032, within(5.0));
        // The shot fired at 512 ms reaches the lower alien, then the upper one, before the next shot.
        run(battle, t, 900);
        assertThat(battle.score()).isEqualTo(2);
        assertThat(battle.aliens()).hasSize(8);
        // The first shot (at 0 ms, beside the aliens) has gone; this is the one fired at 512 ms.
        Shot shot = battle.flyingShots().stream().filter(Shot::isFromSpaceship).findFirst().orElseThrow();
        assertThat(shot.look()).isEqualTo(Shot.Look.REMOVED);
    }

    @Test
    void aShotThatReachesABossCountsOneHitPerFrameItSpentBesideIt() {
        SpaceBattle battle = battle(new Script().aliens(0, 0), 500);
        // A boss on the right (static for 2 s), the spaceship under it.
        battle.addBoss(1000, 50, 0);
        battle.lookAt(1080);
        run(battle, 0, 900);
        // The shot fired at 512 ms reaches it about 250 ms later: some 15 frames.
        assertThat(battle.bossHits()).isGreaterThan(10);
        assertThat(battle.bosses().get(0).opacity(900)).isLessThan(1);
    }

    @Test
    void aBossDiesAfter125HitsAndIsWorth125Points() {
        SpaceBattle battle = battle(new Script().aliens(0, 0), 500);
        battle.addBoss(1000, 50, 0);
        battle.lookAt(1080);
        long t = 0;
        int shots = 0;
        while (!battle.bosses().isEmpty() && t < 60_000) {
            // The spaceship follows the boss.
            Enemy boss = battle.bosses().get(0);
            battle.lookAt(boss.x(t) + boss.width() / 2);
            t = run(battle, t, t + 500);
            shots++;
        }
        assertThat(battle.bosses()).isEmpty();
        assertThat(battle.score()).isEqualTo(125 + battle.aliensKilled());
        // v1: far fewer than the 126 shots of one hit each (some miss while the spaceship catches up).
        assertThat(shots).isLessThan(60);
        assertThat(battle.bossHits()).isZero();
    }

    @Test
    void anAlienShotOnTheSpaceshipEndsTheGame() {
        Script script = new Script().aliens(1000, 50);
        // The first alien fires at the first frame, then never again.
        boolean[] fired = {false};
        script.later = bound -> {
            if (bound == 1500 && !fired[0]) {
                fired[0] = true;
                return 1;
            }
            return 0;
        };
        SpaceBattle battle = battle(script, 500);
        battle.lookAt(1032);
        run(battle, 0, 16);
        Shot enemyShot = battle.flyingShots().stream().filter(s -> !s.isFromSpaceship()).findFirst().orElseThrow();
        assertThat(enemyShot.y()).isEqualTo(50);
        assertThat(enemyShot.x()).isEqualTo(1032);
        run(battle, 32, 14_000);
        assertThat(battle.isLost()).isTrue();
        assertThat(battle.shipShown()).isFalse();
        // The game no longer runs: no new shot.
        int flying = battle.flyingShots().size();
        battle.frame(14_100);
        assertThat(battle.flyingShots().size()).isLessThanOrEqualTo(flying);
    }

    @Test
    void movingIntoAShotEndsTheGameAndV1StillBringsTenNewAliens() {
        // The first alien appears at x 0 (patrol 0..608, played from 1.2 s: at x 364.8) and fires at once.
        Script script = new Script().aliens(0, 50);
        boolean[] fired = {false};
        script.later = bound -> {
            if (bound == 1500 && !fired[0]) {
                fired[0] = true;
                return 1;
            }
            return 0;
        };
        SpaceBattle battle = battle(script, 500);
        // Waits beside the shot (x 396.8) until it is level with the spaceship, then moves into it.
        battle.lookAt(600);
        long t = run(battle, 0, 12_600);
        assertThat(battle.isLost()).isFalse();
        battle.lookAt(406);
        run(battle, t, 13_400);
        assertThat(battle.isLost()).isTrue();
        // Lost during its game loop, v1 went on with it: the aliens, just cleared, came again.
        assertThat(battle.aliens()).hasSize(10);
        assertThat(battle.shownEnemies()).containsAll(battle.aliens());
    }

    @Test
    void aPatrolGoesToItsRightLimitThenBackAndForth() {
        // On the right (x > 3/4 of the free width 1216): limits x - 608 and x; starts at its right limit.
        Patrol patrol = new Patrol(1000, 64, W, 2000, 0);
        assertThat(patrol.left()).isEqualTo(392);
        assertThat(patrol.x(0)).isEqualTo(1000);
        assertThat(patrol.x(2000)).isCloseTo(1000, within(1e-9));
        assertThat(patrol.x(3000)).isCloseTo(696, within(1e-9));
        assertThat(patrol.x(4000)).isCloseTo(392, within(1e-9));
        assertThat(patrol.x(5000)).isCloseTo(696, within(1e-9));
        // In the middle: a quarter of the free width on each side, played from (right % 5) * 2 s / 5.
        Patrol middle = new Patrol(700, 64, W, 2000, 0);
        assertThat(middle.right()).isEqualTo(1004);
        assertThat(middle.x(0)).isCloseTo(700 + 304 * 0.8, within(1e-9));
    }

    @Test
    void shotsMoveAndBossesFadeAsInV1() {
        Shot down = new Shot(false, true, 10, 20, 5, 10, 0, 15_000, H);
        assertThat(down.translateY(7500)).isCloseTo(H / 2, within(1e-9));
        assertThat(down.box(7500).y()).isCloseTo(20 + H / 2, within(1e-9));
        Enemy boss = new Enemy(true, 1000, 50, 160, 200, 0, W, 2000, 0);
        assertThat(boss.opacity(0)).isZero();
        assertThat(boss.opacity(500)).isCloseTo(0.5, within(1e-9));
        assertThat(boss.opacity(1000)).isEqualTo(1);
        boss.blink(2000);
        assertThat(boss.opacity(2250)).isCloseTo(0.5, within(1e-9));
        assertThat(boss.opacity(2500)).isEqualTo(1);
        assertThat(new Box(0, 0, 10, 10).intersects(new Box(10, 10, 5, 5))).isTrue();
        assertThat(new Box(0, 0, 10, 10).intersects(new Box(10.1, 0, 5, 5))).isFalse();
    }
}
