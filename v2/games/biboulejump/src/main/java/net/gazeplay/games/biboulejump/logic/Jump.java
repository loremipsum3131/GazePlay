package net.gazeplay.games.biboulejump.logic;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * The rules and physics of v1 {@code BibouleJump}, frame by frame: Biboule falls, bounces on the platforms it lands on,
 * goes left or right towards the point looked at; the screen scrolls up when it rises above the upper third (the
 * score is the height climbed, in % of the screen), new platforms appear above; the game ends when Biboule falls out
 * of the screen. Distances in pixels of the game area, times in milliseconds.
 */
public final class Jump {

    /** v1 {@code terminalVelocity}, in px/ms. */
    static final double TERMINAL_VELOCITY = 0.8;
    /** v1 gravity, in px/ms². */
    static final double GRAVITY = 0.005;
    /** v1 lateral {@code maxSpeed}, in px/ms. */
    static final double MAX_LATERAL_SPEED = 0.7;
    /** v1: Biboule stops moving sideways within 5 px of the point looked at. */
    static final double DEAD_ZONE = 5;
    /** Number of cloud pictures (v1 {@code clouds} folder). */
    public static final int CLOUD_PICTURES = 2;

    private final double width;
    private final double height;
    private final boolean movingPlatforms;
    private final RandomGenerator random;
    private final double platformWidth;
    private final double platformHeight;
    private final double size;
    private final List<Platform> platforms = new ArrayList<>();
    private final List<Platform> created = new ArrayList<>();
    private Platform highest;
    private double x;
    private double y;
    private double vx;
    private double vy;
    private double targetX;
    private int score;
    private boolean dead;
    private double animationSeconds;

    /** What happened during a frame. */
    public record Step(List<Platform> bounces, int scoreIncrement, List<Platform> removed, List<Platform> created,
                       boolean died) {
    }

    /**
     * A new game (v1 {@code launch}): Biboule in the middle, a cloud just under it, clouds up to one screen above.
     *
     * @param animationSeconds current time of the moving clouds' animation
     */
    public Jump(double width, double height, boolean movingPlatforms, RandomGenerator random, double animationSeconds) {
        this.width = width;
        this.height = height;
        this.movingPlatforms = movingPlatforms;
        this.random = random;
        this.animationSeconds = animationSeconds;
        this.platformHeight = height / 10;
        this.platformWidth = width / 7;
        this.size = height / 6;
        this.x = width / 2;
        this.y = height / 2;
        // v1: the gaze target is reset to the top middle.
        this.targetX = width / 2;
        createPlatform(x + size / 2, y + size + platformHeight, false);
        generatePlatforms(height);
        created.clear();
    }

    /** v1 {@code GAZE_MOVED} / {@code MOUSE_MOVED} on the game area: Biboule goes towards that abscissa. */
    public void lookAt(double gazeX) {
        targetX = gazeX;
    }

    /**
     * Moves the moving clouds to their position at {@code seconds} of their animation (run at the speed ratio, also
     * after the end of the game, as the v1 timelines).
     */
    public void animate(double seconds) {
        animationSeconds = seconds;
        for (Platform platform : platforms) {
            platform.animate(seconds);
        }
    }

    /**
     * One frame of the v1 game loop ({@code handle}).
     *
     * @param elapsed time since the previous frame in ms, already multiplied by the speed ratio
     */
    public Step step(double elapsed) {
        if (dead) {
            return new Step(List.of(), 0, List.of(), List.of(), false);
        }
        // Gravity.
        vy = Math.min(vy + GRAVITY * elapsed, TERMINAL_VELOCITY);
        // Lateral movement.
        double centre = x + size / 2;
        double distance = Math.abs(targetX - centre);
        double direction = distance <= DEAD_ZONE ? 0 : (targetX - centre) / distance;
        vx = distance > MAX_LATERAL_SPEED ? MAX_LATERAL_SPEED * direction : distance * direction;
        y += vy * elapsed;
        x += vx * elapsed;

        List<Platform> bounces = new ArrayList<>();
        if (vy > 0) {
            // Falling: the lower middle of Biboule lands on the platforms (each one it touches bounces it).
            double cx = x + size / 4;
            double cy = y + size * 2 / 3;
            for (Platform platform : platforms) {
                if (platform.collides(cx, cy, size / 2, size / 3)) {
                    vy = -TERMINAL_VELOCITY * platform.bounceFactor();
                    bounces.add(platform);
                }
            }
        }

        int increment = 0;
        List<Platform> removed = new ArrayList<>();
        if (y <= height / 3) {
            double difference = height / 3 - y;
            increment = (int) (difference / height * 100);
            score += increment;
            Iterator<Platform> iterator = platforms.iterator();
            while (iterator.hasNext()) {
                Platform platform = iterator.next();
                platform.scroll(difference);
                if (platform.y() >= height) {
                    removed.add(platform);
                    iterator.remove();
                }
            }
            y += difference;
        }

        if (highest.y() >= -height / 2) {
            generatePlatforms(highest.y());
        }
        List<Platform> newPlatforms = List.copyOf(created);
        created.clear();

        if (y >= height) {
            dead = true;
        }
        return new Step(bounces, increment, removed, newPlatforms, dead);
    }

    /** v1 {@code generatePlatforms}: from {@code bottomLimit} up to one screen above the top. */
    private void generatePlatforms(double bottomLimit) {
        double top = -height;
        double bottom = bottomLimit;
        while (bottom > top) {
            double newX;
            double newY;
            do {
                newX = random.nextInt((int) (width - platformWidth / 2)) + platformWidth / 2;
                newY = bottom - random.nextInt((int) (height / 4));
            } while (Math.abs(newX - highest.x()) >= width / 3);

            if (movingPlatforms && random.nextInt(4) == 0) {
                createPlatform(newX, newY, true);
            } else {
                createPlatform(newX, newY, false);
                if (random.nextInt(5) == 0) {
                    createBouncepad(newX, newY);
                }
            }
            bottom = newY - 2 * platformHeight;
        }
    }

    private void createPlatform(double centerX, double centerY, boolean moving) {
        double left = centerX - platformWidth / 2;
        double top = centerY - platformHeight / 2;
        // v1 draws the cloud picture just after creating the platform, which takes no random number: same order.
        int picture = random.nextInt(CLOUD_PICTURES);
        Platform platform;
        if (moving) {
            platform = Platform.moving(left, top, platformWidth, platformHeight, picture, width, animationSeconds);
            platform.animate(animationSeconds);
        } else {
            platform = new Platform(Platform.Kind.CLOUD, left, top, platformWidth, platformHeight, picture);
        }
        highest = platform;
        platforms.add(platform);
        created.add(platform);
    }

    /** v1 {@code createBouncepad}: a small pad somewhere on the cloud just created. */
    private void createBouncepad(double platformX, double platformY) {
        Platform pad = new Platform(Platform.Kind.BOUNCEPAD,
            platformX + random.nextInt((int) (platformWidth * 4 / 5)) - platformWidth / 2,
            platformY - platformHeight / 3, platformWidth / 5, platformHeight / 3, 0);
        platforms.add(pad);
        created.add(pad);
    }

    /** The platforms on and above the screen, in creation order (v1 drawing order). */
    public List<Platform> platforms() {
        return Collections.unmodifiableList(platforms);
    }

    public double x() {
        return x;
    }

    public double y() {
        return y;
    }

    /** Side of Biboule (v1: a sixth of the height). */
    public double size() {
        return size;
    }

    public int score() {
        return score;
    }

    public boolean isDead() {
        return dead;
    }

    double verticalSpeed() {
        return vy;
    }
}
