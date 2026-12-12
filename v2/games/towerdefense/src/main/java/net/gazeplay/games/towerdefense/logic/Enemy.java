package net.gazeplay.games.towerdefense.logic;

/**
 * An enemy walking along the road (v1 {@code enemies.Enemy}, {@code BasicEnemy}, {@code FastEnemy},
 * {@code TankEnemy}). Positions and speeds in tiles and tiles per frame, as in v1.
 */
public final class Enemy {

    /** The v1 enemy classes. */
    public enum Kind {
        /** v1 {@code BasicEnemy}: 50 HP, reward 5, 1/60 tile per frame. */
        BASIC(50, 5, 1.0 / 60, "basicEnemy"),
        /** v1 {@code FastEnemy}: 50 HP, reward 10, 1.5/60 tile per frame (waves 10, 20...). */
        FAST(50, 10, 1.5 / 60, "fastEnemy"),
        /** v1 {@code TankEnemy}: 100 HP, reward 8, 1/60 tile per frame (waves 15, 25, 35...). */
        TANK(100, 8, 1.0 / 60, "tankEnemy");

        private final double health;
        private final double reward;
        private final double speed;
        private final String image;

        Kind(double health, double reward, double speed, String image) {
            this.health = health;
            this.reward = reward;
            this.speed = speed;
            this.image = image;
        }

        /** Name of the picture ({@code images/<name>.png}). */
        public String image() {
            return image;
        }
    }

    private final TileMap map;
    private final Kind kind;
    private double x;
    private double y;
    private double speedX;
    private double speedY;
    private double maxHealth;
    private double health;
    private boolean reachedEnd;
    private boolean frozen;

    /** An enemy of {@code kind} at the start of the map, heading right (v1 constructor). */
    public Enemy(TileMap map, Kind kind) {
        this.map = map;
        this.kind = kind;
        this.x = map.start().column();
        this.y = map.start().row();
        this.speedX = kind.speed;
        this.maxHealth = kind.health;
        this.health = kind.health;
    }

    /** v1 {@code move}: one frame along the road, turning at its ends; at the castle, {@link #reachedEnd()}. */
    public void move() {
        double newX = x + speedX;
        if (speedX > 0) {
            newX += 1;
        }
        double newY = y + speedY;
        if (speedY > 0) {
            newY += 1;
        }
        int column = (int) newX;
        int row = (int) newY;
        int next = map.tile(column, row);
        if (next == TileMap.ROAD) {
            x += speedX;
            y += speedY;
        } else if (next == TileMap.END) {
            reachedEnd = true;
        } else {
            // Finishes the current tile, then turns.
            if (speedX > 0) {
                x = Math.ceil(x);
            }
            if (speedX < 0) {
                x = Math.floor(x);
            }
            if (speedY > 0) {
                y = Math.ceil(y);
            }
            if (speedY < 0) {
                y = Math.floor(y);
            }
            if (speedX != 0) {
                speedY = Math.abs(speedX);
                speedX = 0;
                if (map.tile((int) x, (int) y - 1) == TileMap.ROAD) {
                    speedY = -speedY;
                }
            } else if (speedY != 0) {
                speedX = Math.abs(speedY);
                speedY = 0;
                if (map.tile((int) x - 1, (int) y) == TileMap.ROAD) {
                    speedX = -speedX;
                }
            }
        }
    }

    /** The kind of enemy. */
    public Kind kind() {
        return kind;
    }

    /** Left edge, in tiles. */
    public double x() {
        return x;
    }

    /** Top edge, in tiles. */
    public double y() {
        return y;
    }

    /** Centre, in tiles. */
    public double centerX() {
        return x + 0.5;
    }

    /** Centre, in tiles. */
    public double centerY() {
        return y + 0.5;
    }

    /** v1 {@code getHitbox}: the middle 0.4 x 0.4 of the tile. */
    public Geometry.Rect hitbox() {
        return new Geometry.Rect(x + 0.3, y + 0.3, 0.4, 0.4);
    }

    /** Horizontal speed, in tiles per frame. */
    public double speedX() {
        return speedX;
    }

    /** Vertical speed, in tiles per frame. */
    public double speedY() {
        return speedY;
    }

    /** v1 {@code getRotation}: 0 right, 180 left, -90 up, 90 down. */
    public double rotation() {
        if (speedX > 0) {
            return 0;
        } else if (speedX < 0) {
            return 180;
        } else if (speedY < 0) {
            return -90;
        } else if (speedY > 0) {
            return 90;
        }
        return 0;
    }

    /** Health left, 1 when full. */
    public double relativeHealth() {
        return health / maxHealth;
    }

    /** Health left. */
    public double health() {
        return health;
    }

    void loseHealth(double value) {
        health -= value;
    }

    void multiplyHealth(double multiplier) {
        maxHealth = maxHealth * multiplier;
        health = maxHealth;
    }

    /** Money earned when it dies. */
    public double reward() {
        return kind.reward;
    }

    /** Whether it reached the castle. */
    public boolean reachedEnd() {
        return reachedEnd;
    }

    /** Whether the blizzard holds it. */
    public boolean isFrozen() {
        return frozen;
    }

    void setFrozen(boolean frozen) {
        this.frozen = frozen;
    }
}
