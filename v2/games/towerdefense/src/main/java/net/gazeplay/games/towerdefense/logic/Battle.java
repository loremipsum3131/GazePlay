package net.gazeplay.games.towerdefense.logic;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.ListIterator;
import java.util.Objects;

/**
 * The game state and its frame-by-frame simulation (v1 {@code TowerDefense}: {@code spawnEnemies},
 * {@code moveEnemies}, {@code Tower.fire}, {@code Projectile.move}, {@code checkColisions}, {@code createWave},
 * {@code createTower}). As in v1, everything advances by one step per displayed frame.
 */
public final class Battle {

    /** v1 {@code START_MONEY}. */
    public static final double START_MONEY = 50;
    /** v1 {@code START_LIFE}. */
    public static final int START_LIFE = 10;
    /** v1 {@code ENEMY_SPAWN_TICK_LIMIT}: an enemy every 61 frames during a wave. */
    public static final int SPAWN_TICK_LIMIT = 60;
    /** v1 {@code EXPLOSION_DAMAGE}. */
    public static final int EXPLOSION_DAMAGE = 5;
    /** v1 {@code EXPLOSION_RADIUS}, in tiles. */
    public static final double EXPLOSION_RADIUS = 1.5;

    /** What the display reacts to. */
    public interface Listener {

        /** An enemy died (v1 {@code playEnemyDeathAnimation}); the reward has been added. */
        void enemyKilled(Enemy enemy);

        /** A tower fired (v1 played {@code piou.mp3}). */
        void towerFired(Tower tower);

        /** The castle lost a life and none is left (v1 {@code playWinTransition}, called at each such loss). */
        void lost();
    }

    private final TileMap map;
    private final Listener listener;
    private final List<Enemy> enemies = new ArrayList<>();
    private final List<Tower> towers = new ArrayList<>();
    private final List<Projectile> projectiles = new ArrayList<>();
    private double money = START_MONEY;
    private int life = START_LIFE;
    private int waveCount;
    private double healthMultiplier;
    private int enemiesToSend;
    private int enemiesSent;
    private int spawnTick;
    private boolean waveButtonShown = true;
    private boolean over;

    public Battle(TileMap map, Listener listener) {
        this.map = Objects.requireNonNull(map, "map");
        this.listener = Objects.requireNonNull(listener, "listener");
    }

    /** One frame of the v1 game loop (without the drawing). Does nothing once {@link #isOver()}. */
    public void tick() {
        if (over) {
            return;
        }
        spawnEnemies();
        moveEnemies();
        for (Tower tower : towers) {
            if (tower.fire(enemies, projectiles)) {
                listener.towerFired(tower);
            }
        }
        for (Projectile projectile : projectiles) {
            projectile.move();
        }
        checkCollisions();
    }

    /** v1 {@code createWave}: 5 then 10 enemies alternately, 25 % more health every two waves. */
    public void sendWave() {
        enemiesSent = 0;
        enemiesToSend = (waveCount % 2 + 1) * 5;
        int pairs = waveCount / 2; // v1: whole pairs of waves
        healthMultiplier = 1 + pairs * 0.25;
        waveCount++;
        waveButtonShown = false;
    }

    /** Outcome of {@link #build}. */
    public enum BuildResult {
        /** Built and paid. */
        BUILT,
        /** v1 "Pas assez d'argent" (also shown when the spot already holds a tower). */
        NOT_ENOUGH_MONEY
    }

    /** v1 {@code createTower}. */
    public BuildResult build(Tower.Kind kind, int column, int row) {
        if (money >= kind.cost() && towerAt(column, row) == null) {
            money -= kind.cost();
            towers.add(new Tower(kind, column, row));
            return BuildResult.BUILT;
        }
        return BuildResult.NOT_ENOUGH_MONEY;
    }

    /** v1 sell icon: the tower removed, its full price refunded. */
    public void sell(int column, int row) {
        Tower tower = towerAt(column, row);
        if (tower != null) {
            money += tower.cost();
            towers.remove(tower);
        }
    }

    /** The tower on a tile, or {@code null}. */
    public Tower towerAt(int column, int row) {
        for (Tower tower : towers) {
            if (tower.column() == column && tower.row() == row) {
                return tower;
            }
        }
        return null;
    }

    /** v1 blizzard: freezes (or frees) the enemies currently on the map. */
    public void freezeAll(boolean frozen) {
        enemies.forEach(enemy -> enemy.setFrozen(frozen));
    }

    private void spawnEnemies() {
        if (enemiesSent < enemiesToSend && spawnTick >= SPAWN_TICK_LIMIT) {
            spawnTick = 0;
            enemiesSent++;
            Enemy.Kind kind;
            if (waveCount % 10 == 0) {
                kind = Enemy.Kind.FAST;
            } else if (waveCount % 5 == 0 && waveCount != 5) {
                kind = Enemy.Kind.TANK;
            } else {
                kind = Enemy.Kind.BASIC;
            }
            Enemy enemy = new Enemy(map, kind);
            enemy.multiplyHealth(healthMultiplier);
            enemies.add(enemy);
        } else {
            spawnTick++;
        }
        if (enemiesSent >= enemiesToSend) {
            waveButtonShown = true;
        }
    }

    private void moveEnemies() {
        Iterator<Enemy> iterator = enemies.iterator();
        while (iterator.hasNext()) {
            Enemy enemy = iterator.next();
            if (!enemy.isFrozen()) {
                enemy.move();
            }
            if (enemy.reachedEnd()) {
                iterator.remove();
                life--;
                if (life <= 0) {
                    // v1: the game loop stops after this frame, the wave button is hidden.
                    over = true;
                    waveButtonShown = false;
                    listener.lost();
                }
            }
        }
    }

    /**
     * v1 {@code checkColisions}, including its quirks: shots leave the screen only while there are enemies (the
     * test is inside the loop on the enemies); a missile that exploded is removed when it still touches an enemy
     * after its 8 pictures. When a second shot hit, in the same frame, an enemy already killed by a first one, v1
     * threw an exception ({@code ListIterator.remove} twice) that ended the frame: the rest of the frame's hits
     * and explosions were lost. That is reproduced by stopping there.
     */
    private void checkCollisions() {
        List<Geometry.Circle> explosions = new ArrayList<>();
        ListIterator<Enemy> enemyIterator = enemies.listIterator();
        while (enemyIterator.hasNext()) {
            Enemy enemy = enemyIterator.next();
            boolean enemyRemoved = false;
            ListIterator<Projectile> projectileIterator = projectiles.listIterator();
            while (projectileIterator.hasNext()) {
                Projectile projectile = projectileIterator.next();
                boolean projectileRemoved = false;
                if (enemy.hitbox().intersects(projectile.hitboxBounds())) {
                    if (projectile.isMissile()) {
                        if (projectile.frameIndex() >= Projectile.EXPLOSION_FRAMES) {
                            projectileIterator.remove();
                            projectileRemoved = true;
                        } else if (projectile.isActive()) {
                            projectile.explode();
                            explosions.add(new Geometry.Circle(projectile.x() + 0.5,
                                projectile.y() + projectile.size() + 0.5, EXPLOSION_RADIUS));
                        }
                    } else {
                        projectileIterator.remove();
                        projectileRemoved = true;
                        enemy.loseHealth(projectile.damage());
                        if (enemy.health() <= 0) {
                            if (enemyRemoved) {
                                return; // v1 IllegalStateException
                            }
                            enemyIterator.remove();
                            enemyRemoved = true;
                            money += enemy.reward();
                            listener.enemyKilled(enemy);
                        }
                    }
                }
                if (projectile.x() < 0 || projectile.x() > map.columns() || projectile.y() < 0
                    || projectile.y() > map.rows()) {
                    if (projectileRemoved) {
                        return; // v1 IllegalStateException
                    }
                    projectileIterator.remove();
                }
            }
        }
        for (Geometry.Circle explosion : explosions) {
            Iterator<Enemy> iterator = enemies.iterator();
            while (iterator.hasNext()) {
                Enemy enemy = iterator.next();
                if (explosion.intersects(enemy.hitbox())) {
                    enemy.loseHealth(EXPLOSION_DAMAGE);
                    if (enemy.health() <= 0) {
                        iterator.remove();
                        money += enemy.reward();
                        listener.enemyKilled(enemy);
                    }
                }
            }
        }
    }

    /** The map. */
    public TileMap map() {
        return map;
    }

    /** Enemies on the map, in the order they came. */
    public List<Enemy> enemies() {
        return Collections.unmodifiableList(enemies);
    }

    /** Towers, in the order they were built. */
    public List<Tower> towers() {
        return Collections.unmodifiableList(towers);
    }

    /** Shots and missiles. */
    public List<Projectile> projectiles() {
        return Collections.unmodifiableList(projectiles);
    }

    /** Money (v1 shows it as a decimal number, "50.0"). */
    public double money() {
        return money;
    }

    /** Lives left (may go below 0 when several enemies reach the castle in the last frame). */
    public int life() {
        return life;
    }

    /** Waves sent. */
    public int waveCount() {
        return waveCount;
    }

    /** Whether the "send next wave" button is shown (v1 {@code sendWaveButton.isVisible()}). */
    public boolean isWaveButtonShown() {
        return waveButtonShown;
    }

    /** Whether the castle has fallen (v1: the game loop stopped). */
    public boolean isOver() {
        return over;
    }
}
