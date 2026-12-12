package net.gazeplay.games.towerdefense.logic;

import java.util.List;

/**
 * A tower (v1 {@code towers.Tower}, {@code BasicTower}, {@code DoubleTower}, {@code MissileTower},
 * {@code CanonTower}): aims at the first enemy in range, ahead of it unless frozen, and fires every
 * {@code fireTickLimit + 1} frames while it has a target.
 */
public final class Tower {

    /** The v1 tower classes (the canon tower is a basic tower with another picture, as in v1). */
    public enum Kind {
        /** v1 {@code BasicTower}. */
        BASIC("basicTower", "craft", 25),
        /** v1 {@code DoubleTower}: two barrels, fires three times as often, costs 50. */
        DOUBLE("doubleTower", "craftdouble", 50),
        /** v1 {@code MissileTower}: missiles that explode, range 5, fires every 121 frames. */
        MISSILE("missileTower", "craft", 25),
        /** v1 {@code CanonTower}. */
        CANON("canonTower", "craft", 25);

        private final String image;
        private final String buildSound;
        private final double cost;

        Kind(String image, String buildSound, double cost) {
            this.image = image;
            this.buildSound = buildSound;
            this.cost = cost;
        }

        /** Name of the picture ({@code images/<name>.png}). */
        public String image() {
            return image;
        }

        /** Name of the sound played when it is built ({@code sounds/<name>.mp3}). */
        public String buildSound() {
            return buildSound;
        }

        /** Price (refunded in full when sold). */
        public double cost() {
            return cost;
        }
    }

    /** Sound of every shot ({@code sounds/piou.mp3}). */
    public static final String FIRE_SOUND = "piou";

    private final Kind kind;
    private final int column;
    private final int row;
    private final double fireTickLimit;
    private final double damage;
    private final double projectileSpeed = 5.0 / 60;
    private final double projectileSize = 0.2;
    private final int range;
    private double rotation;
    private int tick;
    private boolean shootLeft = true;

    public Tower(Kind kind, int column, int row) {
        this.kind = kind;
        this.column = column;
        this.row = row;
        this.fireTickLimit = switch (kind) {
            case DOUBLE -> 20;
            case MISSILE -> 120;
            case BASIC, CANON -> 40;
        };
        this.damage = 5;
        this.range = kind == Kind.MISSILE ? 5 : 3;
    }

    /**
     * v1 {@code fire}: aims at the first enemy of {@code enemies} in range; fires when ready.
     *
     * @return whether it fired (v1 then played {@link #FIRE_SOUND})
     */
    boolean fire(List<Enemy> enemies, List<Projectile> projectiles) {
        Enemy target = null;
        Geometry.Circle reach = new Geometry.Circle(centerX(), centerY(), range);
        for (Enemy enemy : enemies) {
            if (reach.contains(enemy.centerX(), enemy.centerY())) {
                target = enemy;
                break;
            }
        }
        if (target == null) {
            return false;
        }
        double tx = target.centerX() - centerX();
        double ty = target.centerY() - centerY();
        if (!target.isFrozen()) {
            // Shoots ahead of the target.
            double ticksToTarget = Math.sqrt(Math.pow(tx, 2) + Math.pow(ty, 2)) / projectileSpeed;
            tx = target.centerX() + target.speedX() * ticksToTarget - centerX();
            ty = target.centerY() + target.speedY() * ticksToTarget - centerY();
        }
        rotation = Math.toDegrees(Math.atan2(ty, tx)) + 90;
        if (tick++ >= fireTickLimit) {
            tick = 0;
            if (kind == Kind.DOUBLE) {
                shootLeft = !shootLeft;
            }
            double xRatio = tx / (Math.abs(tx) + Math.abs(ty));
            double yRatio = ty / (Math.abs(tx) + Math.abs(ty));
            double startX = projectileStartX();
            double startY = projectileStartY();
            if (kind == Kind.MISSILE) {
                projectiles.add(Projectile.missile(startX, startY, xRatio * projectileSpeed,
                    yRatio * projectileSpeed, rotation, damage));
            } else {
                projectiles.add(Projectile.shot(startX, startY, xRatio * projectileSpeed, yRatio * projectileSpeed,
                    projectileSize, damage));
            }
            return true;
        }
        return false;
    }

    private double projectileStartX() {
        return switch (kind) {
            case MISSILE -> column;
            case DOUBLE -> centerX() + barrelOffset() * Math.cos(Math.toRadians(rotation));
            case BASIC, CANON -> centerX();
        };
    }

    private double projectileStartY() {
        return switch (kind) {
            case MISSILE -> row;
            case DOUBLE -> centerY() + barrelOffset() * Math.sin(Math.toRadians(rotation));
            case BASIC, CANON -> centerY();
        };
    }

    /** v1 {@code DoubleTower.getProjectileStart}: one barrel or the other, 0.15 tile from the centre. */
    private double barrelOffset() {
        return shootLeft ? 0.15 : -0.15;
    }

    /** The kind of tower. */
    public Kind kind() {
        return kind;
    }

    /** Its tile. */
    public int column() {
        return column;
    }

    /** Its tile. */
    public int row() {
        return row;
    }

    /** Centre, in tiles. */
    public double centerX() {
        return column + 0.5;
    }

    /** Centre, in tiles. */
    public double centerY() {
        return row + 0.5;
    }

    /** Angle of its picture. */
    public double rotation() {
        return rotation;
    }

    /** Damage of a shot (v1 {@code damage}, shown as "Dégâts"). */
    public double damage() {
        return damage;
    }

    /** Range, in tiles (v1 {@code range}, shown as "Portée"). */
    public int range() {
        return range;
    }

    /** Speed of its shots, in tiles per frame (v1 {@code projSpeed}, shown as "Vitesse"). */
    public double projectileSpeed() {
        return projectileSpeed;
    }

    /** Price. */
    public double cost() {
        return kind.cost();
    }
}
