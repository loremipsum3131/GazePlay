package net.gazeplay.games.space.logic;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.random.RandomGenerator;

/**
 * The rules of v1 {@code SpaceGame}, frame by frame. The spaceship, at the bottom, goes towards the abscissa looked at
 * and fires every 500 ms; ten aliens patrol at the top, now and then move down or up, and fire at random (1 in 1500
 * per frame each); when they are all destroyed, ten more come; after 24 aliens destroyed (then 49, 74...), a boss
 * comes, fires more often (1 in 240) and takes 125 hits. An alien is worth 1 point, a boss 125. A shot that touches the
 * spaceship ends the game.
 * <p>
 * v1 detected collisions with listeners created at every frame and never removed ({@link Shot}); their effect is
 * reproduced here, as the player saw it: a shot that destroyed an alien disappears but goes on, invisible, destroying
 * the other aliens it touches, and a shot that reaches a boss counts one hit per frame it spent beside it before. Times
 * in milliseconds of the frame clock; distances in pixels of the game area.
 */
public final class SpaceBattle {

    /** v1: a shot of the spaceship every 500 ms. */
    static final long FIRE_PERIOD = 500;
    /** v1 enemy shots: 15 s to go down one screen height. */
    static final long ENEMY_SHOT = 15_000;
    /** v1 lateral {@code maxSpeed}, in px/ms. */
    static final double MAX_SPEED = 0.7;
    /** v1: the spaceship stops within 5 px of the abscissa looked at. */
    static final double DEAD_ZONE = 5;
    /** v1: the aliens move vertically every 300 frames. */
    static final int FRAMES_BETWEEN_MOVES = 300;
    /** v1 {@code Boss.healthPoint}. */
    static final int BOSS_HEALTH = 125;
    /** v1 score of a boss. */
    static final int BOSS_POINTS = 125;
    static final int ALIENS = 10;
    /** Number of alien pictures (v1 {@code alien} folder). */
    public static final int ALIEN_PICTURES = 5;

    /** The two v1 spaceship pictures, whose collision boxes differ. */
    public enum Ship {
        /** {@code spaceship.gif}: collision box 4/5 of the width. */
        SPACESHIP,
        /** {@code spaceship3.gif}: collision box 3/4 of the width. */
        SPACESHIP3
    }

    private final double width;
    private final double height;
    private final long shotDuration;
    private final double speedFactor;
    private final double legMillis;
    private final RandomGenerator random;
    private final double shipWidth;
    private final double shipHeight;
    private final double shipY;

    private Ship ship;
    private double shipX;
    private double targetX;
    private boolean dead;
    private boolean shipShown;
    private long lastTick;
    private long lastShot = Long.MIN_VALUE;
    private int frames;
    private int bossHits;
    private int score;
    private final List<Enemy> aliens = new ArrayList<>();
    private final List<Enemy> bosses = new ArrayList<>();
    private final Set<Enemy> aliensKilled = new LinkedHashSet<>();
    private final Set<Enemy> bossesKilled = new LinkedHashSet<>();
    /** v1 {@code bulletListRec}, {@code bulletAlienListRec}, {@code bulletBossListRec}. */
    private final List<Shot> listedShots = new ArrayList<>();
    private final List<Shot> enemyShots = new ArrayList<>();
    /** Everything shown (v1 nodes in the scene), including the remains of a lost game. */
    private final List<Enemy> shownEnemies = new ArrayList<>();
    private final List<Shot> flyingShots = new ArrayList<>();

    /**
     * @param shotMillis duration of the spaceship's shots up one screen height (the variant)
     * @param speedRatio {@code ANIMATION_SPEED_RATIO}: v1 only slowed the game down ({@code max(1 / ratio, 1)})
     */
    public SpaceBattle(double width, double height, long shotMillis, double speedRatio, RandomGenerator random) {
        this.width = width;
        this.height = height;
        this.shotDuration = shotMillis;
        double slowdown = Math.max(1 / speedRatio, 1.0);
        this.speedFactor = 1 / slowdown;
        this.legMillis = 2000 * slowdown;
        this.random = random;
        this.shipWidth = width / 8;
        this.shipHeight = height / 7;
        this.shipY = 6 * height / 7;
    }

    /** v1 {@code launch}: a new game with {@code chosen} as spaceship (drawn before the aliens). */
    public void start(Ship chosen, long now) {
        this.ship = chosen;
        aliens.clear();
        bosses.clear();
        aliensKilled.clear();
        bossesKilled.clear();
        listedShots.clear();
        enemyShots.clear();
        shownEnemies.clear();
        flyingShots.clear();
        shipX = width / 2;
        targetX = width / 2;
        shipShown = true;
        dead = false;
        lastTick = Long.MIN_VALUE;
        bossHits = 0;
        score = 0;
        spawnAliens(now);
    }

    /** v1 {@code GAZE_MOVED} / {@code MOUSE_MOVED}: the spaceship goes towards that abscissa. */
    public void lookAt(double x) {
        targetX = x;
    }

    /** One frame (v1: the animations, then {@code handle}). Does nothing once the game is lost. */
    public void frame(long now) {
        removeFinishedShots(now);
        if (dead) {
            return;
        }
        // Animations of the pulse: the shots and enemies move, the v1 listeners fire.
        checkShipShots(now);
        checkEnemyShots(now);
        if (dead) {
            // v1 stop() before its game loop ran in this pulse.
            return;
        }
        double elapsed = lastTick == Long.MIN_VALUE ? 0 : now - lastTick;
        lastTick = now;
        moveShip(elapsed * speedFactor);
        // The collision box moved: the listeners on it fire. v1 then runs the rest of the loop even if lost.
        checkEnemyShots(now);
        moveAliensVertically(now);
        fire(now);
        alienShots(now);
        if (aliens.isEmpty()) {
            spawnAliens(now);
        }
        if (bosses.isEmpty() && aliensKilled.size() % 25 == 24) {
            double x = random.nextInt((int) width);
            double y = random.nextInt((int) (height / 2));
            addBoss(x, y, now);
        }
        bossShots(now);
    }

    /** v1 {@code createBoss}. */
    void addBoss(double x, double y, long now) {
        Enemy boss = new Enemy(true, x, y, width / 8, height / 4, 0, width, legMillis, now);
        bosses.add(boss);
        shownEnemies.add(boss);
    }

    private void removeFinishedShots(long now) {
        flyingShots.removeIf(shot -> shot.finished(now));
        listedShots.removeIf(shot -> shot.finished(now));
        enemyShots.removeIf(shot -> shot.finished(now));
    }

    private void moveShip(double elapsed) {
        double centre = shipX + shipWidth / 2;
        double distance = Math.floor(Math.abs(targetX - centre));
        double direction = distance <= DEAD_ZONE ? 0 : (targetX - centre) / distance;
        double speed = distance > MAX_SPEED ? MAX_SPEED * direction : 0;
        shipX += speed * elapsed;
    }

    /** The v1 listeners of the spaceship's shots, when a shot starts touching an enemy. */
    private void checkShipShots(long now) {
        for (Shot shot : List.copyOf(flyingShots)) {
            if (!shot.isFromSpaceship()) {
                continue;
            }
            Box box = shot.box(now);
            for (var entry : List.copyOf(shot.watches().entrySet())) {
                Enemy enemy = entry.getKey();
                Shot.Watch watch = entry.getValue();
                boolean touching = box.intersects(enemy.box(now));
                if (touching && !watch.touching) {
                    if (enemy.isBoss()) {
                        for (int i = 0; i < watch.listeners; i++) {
                            hitBoss(shot, enemy, now);
                        }
                    } else {
                        hitAlien(shot, enemy);
                    }
                }
                watch.touching = touching;
            }
        }
    }

    private void hitAlien(Shot shot, Enemy alien) {
        if (aliensKilled.add(alien)) {
            listedShots.remove(shot);
            shot.unlist();
            aliens.remove(alien);
            shownEnemies.remove(alien);
            shot.remove();
            updateScore();
        }
    }

    private void hitBoss(Shot shot, Enemy boss, long now) {
        listedShots.remove(shot);
        shot.unlist();
        if (bossHits < BOSS_HEALTH) {
            if (!bossesKilled.contains(boss)) {
                bossHits++;
                boss.blink(now);
                shot.fade(now);
            }
        } else if (bossesKilled.add(boss)) {
            bosses.remove(boss);
            shownEnemies.remove(boss);
            shot.remove();
            bossHits = 0;
            updateScore();
        }
    }

    private void updateScore() {
        score = aliensKilled.size() + bossesKilled.size() * BOSS_POINTS;
    }

    /** The v1 listeners of the enemies' shots on the spaceship's collision box. */
    private void checkEnemyShots(long now) {
        if (dead) {
            return;
        }
        Box collider = collider();
        for (Shot shot : List.copyOf(enemyShots)) {
            boolean touching = shot.box(now).intersects(collider);
            if (touching && !shot.touching()) {
                if (shot.isFromBoss()) {
                    shot.remove();
                }
                die();
                return;
            }
            shot.touching(touching);
        }
    }

    /** v1 {@code removeAll} then {@code death}: the lists are emptied, what is shown stays (but the spaceship). */
    private void die() {
        dead = true;
        listedShots.clear();
        enemyShots.clear();
        aliens.clear();
        shipShown = false;
    }

    private void moveAliensVertically(long now) {
        frames++;
        if (frames == FRAMES_BETWEEN_MOVES) {
            for (Enemy alien : aliens) {
                if (random.nextBoolean()) {
                    alien.moveTo(200, now);
                } else {
                    alien.moveTo(-50, now);
                    if (alien.baseY() <= 50) {
                        alien.moveTo(200, now);
                    }
                }
            }
            frames = 0;
        }
    }

    private void fire(long now) {
        if (lastShot == Long.MIN_VALUE || now - lastShot >= FIRE_PERIOD) {
            Shot shot = new Shot(true, false, shipX + shipWidth / 2, shipY - shipHeight / 3, shipHeight / 6,
                shipHeight / 3, now, shotDuration, height);
            listedShots.add(shot);
            flyingShots.add(shot);
            lastShot = now;
        }
        for (Shot shot : listedShots) {
            Box box = shot.box(now);
            for (Enemy alien : aliens) {
                watch(shot, alien, box, now);
            }
            for (Enemy boss : bosses) {
                watch(shot, boss, box, now);
            }
        }
    }

    private static void watch(Shot shot, Enemy enemy, Box box, long now) {
        Shot.Watch watch = shot.watches().computeIfAbsent(enemy, e -> new Shot.Watch(box.intersects(e.box(now))));
        watch.listeners++;
    }

    private void alienShots(long now) {
        Box collider = collider();
        for (Enemy alien : aliens) {
            if (random.nextInt(1500) == 1) {
                Shot shot = new Shot(false, false, alien.x(now) + alien.width() / 2, alien.baseY(), shipHeight / 6,
                    shipHeight / 3, now, ENEMY_SHOT, height);
                shot.touching(shot.box(now).intersects(collider));
                enemyShots.add(shot);
                flyingShots.add(shot);
            }
        }
    }

    private void bossShots(long now) {
        Box collider = collider();
        for (Enemy boss : bosses) {
            if (random.nextInt(240) == 1) {
                Shot shot = new Shot(false, true, boss.x(now) + boss.width() / 2, boss.baseY(), shipHeight / 4,
                    shipHeight / 2, now, ENEMY_SHOT, height);
                shot.touching(shot.box(now).intersects(collider));
                if (!dead) {
                    enemyShots.add(shot);
                }
                flyingShots.add(shot);
            }
        }
    }

    private void spawnAliens(long now) {
        while (aliens.size() < ALIENS) {
            double x = random.nextInt((int) width);
            double y = random.nextInt((int) (height / 4));
            // v1 draws the picture after creating the alien, which takes no random number: same order.
            int picture = random.nextInt(ALIEN_PICTURES);
            Enemy alien = new Enemy(false, x, y, width / 20, height / 10, picture, width, legMillis, now);
            aliens.add(alien);
            shownEnemies.add(alien);
        }
    }

    /** The v1 collision box of the spaceship: low in the picture, narrower than it. */
    public Box collider() {
        double colliderWidth = ship == Ship.SPACESHIP3 ? shipWidth * 3 / 4 : shipWidth * 4 / 5;
        return new Box(shipX + shipWidth / 10, shipY + shipHeight / 2, colliderWidth, shipHeight / 5);
    }

    /** The spaceship's picture. */
    public Ship ship() {
        return ship;
    }

    public double shipX() {
        return shipX;
    }

    public double shipY() {
        return shipY;
    }

    public double shipWidth() {
        return shipWidth;
    }

    public double shipHeight() {
        return shipHeight;
    }

    /** Whether the spaceship is shown (not after it was destroyed). */
    public boolean shipShown() {
        return shipShown;
    }

    public boolean isLost() {
        return dead;
    }

    /** Aliens destroyed plus 125 per boss. */
    public int score() {
        return score;
    }

    /** Aliens and bosses shown, in order of appearance. */
    public List<Enemy> shownEnemies() {
        return Collections.unmodifiableList(shownEnemies);
    }

    /** Shots shown or flying invisible, in order. */
    public List<Shot> flyingShots() {
        return Collections.unmodifiableList(flyingShots);
    }

    /** Aliens in play. */
    public List<Enemy> aliens() {
        return Collections.unmodifiableList(aliens);
    }

    /** Bosses in play. */
    public List<Enemy> bosses() {
        return Collections.unmodifiableList(bosses);
    }

    int bossHits() {
        return bossHits;
    }

    int aliensKilled() {
        return aliensKilled.size();
    }
}
