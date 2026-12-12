package net.gazeplay.games.towerdefense.logic;

import net.gazeplay.games.towerdefense.logic.Battle.BuildResult;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class BattleTest {

    /** Records the events of the battle. */
    private static final class Events implements Battle.Listener {
        private final List<Enemy> killed = new ArrayList<>();
        private int shots;
        private int lost;

        @Override
        public void enemyKilled(Enemy enemy) {
            killed.add(enemy);
        }

        @Override
        public void towerFired(Tower tower) {
            shots++;
        }

        @Override
        public void lost() {
            lost++;
        }
    }

    private final Events events = new Events();

    @Test
    void startsWithV1Values() {
        Battle battle = new Battle(TileMap.one(), events);
        assertThat(battle.money()).isEqualTo(50.0);
        assertThat(battle.life()).isEqualTo(10);
        assertThat(battle.waveCount()).isZero();
        assertThat(battle.isWaveButtonShown()).isTrue();
        assertThat(battle.map().turrets()).hasSize(9);
        assertThat(TileMap.two().turrets()).hasSize(9);
    }

    @Test
    void wavesAlternateFiveAndTenEnemiesEverySixtyOneFrames() {
        Battle battle = new Battle(TileMap.one(), events);
        run(battle, 100); // idle: the spawn counter keeps counting
        battle.sendWave();
        assertThat(battle.waveCount()).isEqualTo(1);
        assertThat(battle.isWaveButtonShown()).isFalse();

        battle.tick();
        assertThat(battle.enemies()).hasSize(1); // at once, the counter was already over 60
        run(battle, 60);
        assertThat(battle.enemies()).hasSize(1);
        battle.tick();
        assertThat(battle.enemies()).hasSize(2);
        run(battle, 3 * 61);
        assertThat(battle.enemies()).hasSize(5);
        assertThat(battle.isWaveButtonShown()).isTrue();

        battle.sendWave();
        run(battle, 10 * 61);
        assertThat(battle.enemies().size() + (Battle.START_LIFE - battle.life())).isEqualTo(15);
    }

    @Test
    void waveKindsAndHealthFollowV1() {
        // A road without castle: the enemies walk back and forth, no life is lost.
        Battle battle = new Battle(TileMap.of(new int[][] {{8, 1, 1, 1, 1, 1, 0}}), events);
        List<Enemy.Kind> kinds = new ArrayList<>();
        List<Double> health = new ArrayList<>();
        for (int wave = 1; wave <= 15; wave++) {
            battle.sendWave();
            run(battle, 61);
            Enemy last = battle.enemies().getLast();
            kinds.add(last.kind());
            health.add(last.health());
            run(battle, 61 * 10);
        }
        assertThat(battle.life()).isEqualTo(Battle.START_LIFE);
        assertThat(kinds.get(4)).isEqualTo(Enemy.Kind.BASIC); // wave 5: never a tank
        assertThat(kinds.get(9)).isEqualTo(Enemy.Kind.FAST); // wave 10
        assertThat(kinds.get(14)).isEqualTo(Enemy.Kind.TANK); // wave 15
        assertThat(kinds.get(0)).isEqualTo(Enemy.Kind.BASIC);
        // 1 + (wave before / 2) * 0.25
        assertThat(health.get(0)).isEqualTo(50.0);
        assertThat(health.get(1)).isEqualTo(50.0);
        assertThat(health.get(2)).isEqualTo(62.5);
        assertThat(health.get(14)).isEqualTo(100 * 2.75);
    }

    @Test
    void enemiesFollowTheRoadToTheCastleAndTenLossesEndTheGame() {
        Battle battle = new Battle(TileMap.one(), events);
        battle.sendWave();
        // Map 1: about 47 road tiles from the start to the castle, at a tile per second (60 frames).
        int frames = 0;
        while (battle.life() == Battle.START_LIFE && frames < 5000) {
            battle.tick();
            frames++;
        }
        assertThat(battle.life()).isEqualTo(Battle.START_LIFE - 1);
        assertThat(frames).isBetween(46 * 60, 48 * 60);

        battle.sendWave();
        run(battle, 5000);
        battle.sendWave();
        run(battle, 5000);
        assertThat(battle.life()).isLessThanOrEqualTo(0);
        assertThat(battle.isOver()).isTrue();
        assertThat(events.lost).isPositive();
        assertThat(battle.isWaveButtonShown()).isFalse();

        // The loop is stopped: nothing moves any more, even a new wave.
        int left = battle.enemies().size();
        battle.sendWave();
        run(battle, 500);
        assertThat(battle.enemies()).hasSize(left);
    }

    @Test
    void enemiesOnMapTwoReachTheCastleToo() {
        Battle battle = new Battle(TileMap.two(), events);
        battle.sendWave();
        run(battle, 5000);
        assertThat(battle.life()).isEqualTo(Battle.START_LIFE - 5);
    }

    @Test
    void towersKillEnemiesForMoney() {
        Battle battle = new Battle(TileMap.one(), events);
        // Two basic towers near the start of the road.
        assertThat(battle.build(Tower.Kind.BASIC, 18, 3)).isEqualTo(BuildResult.BUILT);
        assertThat(battle.build(Tower.Kind.BASIC, 16, 6)).isEqualTo(BuildResult.BUILT);
        assertThat(battle.money()).isZero();
        battle.sendWave();
        run(battle, 5000);
        assertThat(events.shots).isPositive();
        assertThat(events.killed).isNotEmpty();
        assertThat(battle.money()).isEqualTo(5.0 * events.killed.size());
        assertThat(battle.life()).isEqualTo(Battle.START_LIFE - (5 - events.killed.size()));
    }

    @Test
    void missilesExplodeAndHurtAroundThem() {
        Battle battle = new Battle(TileMap.one(), events);
        battle.build(Tower.Kind.MISSILE, 16, 6);
        battle.sendWave();
        boolean exploded = false;
        for (int frame = 0; frame < 5000; frame++) {
            battle.tick();
            exploded |= battle.projectiles().stream().anyMatch(p -> p.isMissile() && !p.isActive());
        }
        assertThat(exploded).isTrue();
        assertThat(events.killed).isNotEmpty();
    }

    @Test
    void buildingNeedsMoneyAndAFreeSpotAndSellingRefunds() {
        Battle battle = new Battle(TileMap.one(), events);
        assertThat(battle.build(Tower.Kind.DOUBLE, 5, 3)).isEqualTo(BuildResult.BUILT);
        assertThat(battle.money()).isZero();
        assertThat(battle.build(Tower.Kind.BASIC, 7, 3)).isEqualTo(BuildResult.NOT_ENOUGH_MONEY);
        battle.sell(5, 3);
        assertThat(battle.money()).isEqualTo(50.0);
        assertThat(battle.towerAt(5, 3)).isNull();

        assertThat(battle.build(Tower.Kind.CANON, 5, 3)).isEqualTo(BuildResult.BUILT);
        assertThat(battle.build(Tower.Kind.BASIC, 5, 3)).isEqualTo(BuildResult.NOT_ENOUGH_MONEY);
        assertThat(battle.money()).isEqualTo(25.0);
        assertThat(battle.towerAt(5, 3).kind()).isEqualTo(Tower.Kind.CANON);
        assertThat(battle.towerAt(5, 3).range()).isEqualTo(3);
        assertThat(battle.towerAt(5, 3).damage()).isEqualTo(5.0);
    }

    @Test
    void frozenEnemiesDoNotMove() {
        Battle battle = new Battle(TileMap.one(), events);
        battle.sendWave();
        run(battle, 120);
        Enemy enemy = battle.enemies().getFirst();
        double x = enemy.x();
        double y = enemy.y();
        battle.freezeAll(true);
        run(battle, 60);
        assertThat(enemy.x()).isEqualTo(x);
        assertThat(enemy.y()).isEqualTo(y);
        assertThat(enemy.isFrozen()).isTrue();
        // Enemies coming during the blizzard are not frozen.
        assertThat(battle.enemies().getLast().isFrozen()).isFalse();
        battle.freezeAll(false);
        run(battle, 60);
        assertThat(enemy.x() != x || enemy.y() != y).isTrue();
    }

    @Test
    void blizzardCooldownCountsWholeSeconds() {
        Blizzard blizzard = new Blizzard();
        long second = Duration.ofSeconds(1).toNanos();
        assertThat(blizzard.isReady(0)).isTrue();
        blizzard.trigger(1000 * second);
        assertThat(blizzard.isReady(1000 * second + 29 * second + second - 1)).isFalse();
        assertThat(blizzard.isReady(1030 * second)).isTrue();
        assertThat(blizzard.cooldownAngle(1000 * second)).isEqualTo(360.0);
        assertThat(blizzard.cooldownAngle(1000 * second + second - 1)).isEqualTo(360.0);
        assertThat(blizzard.cooldownAngle(1015 * second)).isEqualTo(180.0);
        assertThat(blizzard.cooldownAngle(1030 * second)).isZero();
        assertThat(blizzard.cooldownAngle(1031 * second)).isNegative();
    }

    @Test
    void geometryLikeJavaFx() {
        Geometry.Rect rect = new Geometry.Rect(0, 0, 1, 1);
        assertThat(rect.intersects(new Geometry.Rect(0.5, 0.5, 1, 1))).isTrue();
        assertThat(rect.intersects(new Geometry.Rect(1, 0, 1, 1))).isFalse(); // touching only
        Geometry.Circle circle = new Geometry.Circle(0, 0, 1);
        assertThat(circle.contains(0.5, 0.5)).isTrue();
        assertThat(circle.contains(1, 0)).isFalse();
        assertThat(circle.intersects(new Geometry.Rect(0.6, 0.6, 1, 1))).isTrue();
        assertThat(circle.intersects(new Geometry.Rect(0.8, 0.8, 1, 1))).isFalse();
        assertThat(circle.bounds()).isEqualTo(new Geometry.Rect(-1, -1, 2, 2));
    }

    private static void run(Battle battle, int frames) {
        for (int frame = 0; frame < frames; frame++) {
            battle.tick();
        }
    }
}
