package net.gazeplay.games.gazerace.logic;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * Rules of GazeRace (v1 {@code GazeRace}, {@code Player}, {@code Car}): the player's car drives towards the point
 * looked at between the walls of the road; other cars come in both lanes, faster and faster; touching one costs a
 * life (3 lives) and makes the player blink, invincible, for about 4 s; a goal every 3 s survived. v1 counted its
 * time in frames (60 per "second"): so does this class, one {@link #frame()} per JavaFX frame. Without JavaFX.
 */
public final class Race {

    /** Speed of the player's car, in pixels per frame (v1 {@code Player.speed}). */
    public static final double PLAYER_SPEED = 7;
    /** Lives of the player (v1 {@code health}). */
    public static final int LIVES = 3;
    /** Speed of the road at the start and after each hit (v1 {@code mphGeneral}). */
    public static final double START_SPEED = 5;

    private final boolean horizontal;
    private final double width;
    private final double height;
    private final RandomGenerator random;
    private final List<Car.Colour> colours = new ArrayList<>(List.of(Car.Colour.values()));
    private final List<Body> walls = new ArrayList<>();
    /** v1 {@code obstacles}, in the same order (collisions stop at the first one). */
    private final List<Body> obstacles = new ArrayList<>();
    private final List<Car> cars = new ArrayList<>();
    private final List<Stripe> cones = new ArrayList<>();
    private final List<Stripe> topLanes = new ArrayList<>();
    private final List<Stripe> bottomLanes = new ArrayList<>();
    private final List<Flash> flashes = new ArrayList<>();
    private final Body player;
    private final Body divider;
    private double targetX = 300;
    private double targetY = 300;
    private double speed = START_SPEED;
    private int health = LIVES;
    private boolean dead;
    private boolean running = true;
    private boolean over;
    private long frame;
    private int frames;
    private int seconds;
    private int goals;
    private int shownScore;
    private int hits;
    // v1 startTimerInvincible
    private boolean invincible;
    private boolean blinking;
    private long blinkBorn;
    private int blinkFrames;
    private int blinkSeconds;
    private boolean blink;
    private boolean blinkVisible = true;
    private boolean playerShown = true;

    /**
     * A race on an area of {@code width} x {@code height}, played horizontally (cars to the left and to the right)
     * or vertically.
     */
    public Race(boolean horizontal, double width, double height, RandomGenerator random) {
        this.horizontal = horizontal;
        this.width = width;
        this.height = height;
        this.random = random;
        // v1 initGameBox: four walls, two of them transparent, and two transparent barriers outside the area.
        Body up = new Body(Body.Kind.WALL, 0, 0, width, 50, horizontal);
        Body down = new Body(Body.Kind.WALL, 0, height - 50, width, 50, horizontal);
        Body left = new Body(Body.Kind.WALL, 0, 0, 50, height, !horizontal);
        Body right = new Body(Body.Kind.WALL, width - 50, 0, 50, height, !horizontal);
        Body leftBarrier;
        Body rightBarrier;
        if (horizontal) {
            leftBarrier = new Body(Body.Kind.BARRIER, -60, height / 2 + 50, 50, height, false);
            rightBarrier = new Body(Body.Kind.BARRIER, width + 50, -60, 50, height / 2 - 50, false);
        } else {
            leftBarrier = new Body(Body.Kind.BARRIER, -60, -60, width / 2 - 25, 50, false);
            rightBarrier = new Body(Body.Kind.BARRIER, width / 2 + 25, height + 60, width, 50, false);
        }
        walls.addAll(List.of(up, down, left, right, leftBarrier, rightBarrier));
        obstacles.addAll(walls);
        // v1 startGame
        Collections.shuffle(colours, random);
        player = horizontal ? new Body(Body.Kind.PLAYER, 300, 300, 125, 75, true)
            : new Body(Body.Kind.PLAYER, 300, 300, 75, 125, true);
        obstacles.add(player);
        int count = 0;
        for (int spacing = 0; spacing <= width; spacing += 300) {
            count++;
        }
        count *= 3;
        for (int i = 0; i < count; i++) {
            int spacing = 300 * i;
            if (horizontal) {
                topLanes.add(new Stripe(false, spacing, height / 4, 200, 50, speed, true, 0));
                bottomLanes.add(new Stripe(false, spacing, height * 0.75, 200, 50, speed, true, 0));
            } else {
                topLanes.add(new Stripe(false, width / 4, height - spacing, 50, 250, speed, false, 0));
                bottomLanes.add(new Stripe(false, width * 0.75, height - spacing, 50, 250, speed, false, 0));
            }
        }
        divider = horizontal ? new Body(Body.Kind.WALL, 0, height / 2 - 25, width, 50, true)
            : new Body(Body.Kind.WALL, width / 2 - 25, 0, 50, height, true);
    }

    /** The last point looked at (v1 {@code target}, (300, 300) at first). */
    public void pointAt(double x, double y) {
        targetX = x;
        targetY = y;
    }

    /** One frame: every v1 timer once, in the v1 order. Returns the goals reached during it. */
    public int frame() {
        if (over) {
            return 0;
        }
        frame++;
        // v1 Player.playerAnimationMovement
        if (!dead) {
            if (health == 0) {
                dead = true;
            }
            movePlayer();
        }
        // v1 BackgroundRoad timers
        for (int i = 0; i < topLanes.size(); i++) {
            topLanes.get(i).move(frame, height);
            bottomLanes.get(i).move(frame, height);
        }
        int reached = running ? general() : 0;
        for (Car car : cars) {
            car.move(frame);
        }
        // Not in v1, invisible: a car gone 1100 pixels past an edge never comes back nor meets anything (its
        // timer ran for ever in v1).
        for (Car car : List.copyOf(cars)) {
            if (car.x() < -1100 - car.width() || car.x() > width + 1100 || car.y() < -1100 - car.height()
                || car.y() > height + 1100) {
                cars.remove(car);
                obstacles.remove(car);
            }
        }
        for (Stripe cone : cones) {
            cone.move(frame, height);
        }
        blinkFrame();
        for (Flash flash : flashes) {
            if (flash.frame(frame) && flash.player()) {
                // v1 endOfGame
                running = false;
                over = true;
            }
        }
        flashes.removeIf(Flash::over);
        return reached;
    }

    /** v1 {@code generalAnimation}. */
    private int general() {
        int reached = 0;
        if (topLanes.size() > 6) {
            if (horizontal ? topLanes.get(6).x() <= 0 : topLanes.get(6).y() >= height) {
                resetLanes();
            }
        }
        if (frames == 30) {
            int count = random.nextInt(2, 4);
            for (int i = 0; i < count; i++) {
                addCar();
            }
        }
        if (frames == 10) {
            shownScore = goals;
        }
        if (frames == 60) {
            seconds++;
            if (seconds % 12 == 0) {
                Stripe cone = horizontal
                    ? new Stripe(true, width + 500, height / 2 - 25, 300, 50, speed, true, frame)
                    : new Stripe(true, width / 2 - 25, -500, 50, 300, speed, false, frame);
                cones.add(cone);
                obstacles.add(cone);
            }
            if (speed <= 15) {
                speed += 0.2;
            }
            if (seconds % 3 == 0) {
                goals++;
                reached++;
            }
            // v1 updateSpeedObject: not the cones, which keep their first speed.
            for (Car car : cars) {
                car.speed = speed;
            }
            for (int i = 0; i < topLanes.size(); i++) {
                topLanes.get(i).speed = speed;
                bottomLanes.get(i).speed = speed;
            }
            frames = 0;
        }
        frames++;
        return reached;
    }

    private void resetLanes() {
        for (int i = 0; i < topLanes.size(); i++) {
            for (Stripe lane : List.of(topLanes.get(i), bottomLanes.get(i))) {
                if (horizontal) {
                    lane.x = 300 * i;
                } else {
                    lane.y = height - 300 * i;
                }
            }
        }
    }

    /** v1 {@code generateCar}: tried again until the new car touches nothing. */
    private void addCar() {
        while (true) {
            Collections.shuffle(colours, random);
            boolean toTheLeft = random.nextInt(1, 3) == 1;
            double x;
            double y;
            double carWidth;
            double carHeight;
            boolean valid;
            if (horizontal) {
                carWidth = 125;
                carHeight = 75;
                if (toTheLeft) {
                    x = random.nextDouble(width + 250, width + 1000);
                    y = random.nextDouble(height / 2 + 50, height - 125);
                } else {
                    x = random.nextDouble(-1000, -250);
                    y = random.nextDouble(100, height / 2 - 100);
                }
                valid = !touchesAnObstacle(x, y, carWidth, carHeight)
                    && !(y > height / 2 - 25 && y < height / 2 + 25);
            } else {
                carWidth = 75;
                carHeight = 125;
                if (toTheLeft) {
                    x = random.nextDouble(150, width / 2 - 100);
                    y = random.nextDouble(height + 250, height + 1000);
                } else {
                    x = random.nextDouble(width / 2 + 25, width - 150);
                    y = random.nextDouble(-1000, -250);
                }
                valid = !touchesAnObstacle(x, y, carWidth, carHeight);
            }
            if (valid) {
                Car.Direction direction;
                if (horizontal) {
                    direction = toTheLeft ? Car.Direction.LEFT : Car.Direction.RIGHT;
                } else {
                    direction = x > width / 2 + 50 && x < width ? Car.Direction.UP : Car.Direction.DOWN;
                }
                Car car = new Car(x, y, carWidth, carHeight, speed, direction, colours.getFirst(), frame);
                obstacles.add(car);
                cars.add(car);
                return;
            }
        }
    }

    private boolean touchesAnObstacle(double x, double y, double w, double h) {
        for (Body obstacle : obstacles) {
            if (obstacle.overlaps(x, y, w, h)) {
                return true;
            }
        }
        return false;
    }

    /** v1 {@code playerMoveMouse}: towards the target, each axis stopped by the walls. */
    private void movePlayer() {
        double dx = targetX - player.x() - player.width() / 2;
        double dy = targetY - player.y() - player.height() / 2;
        double distance = Math.sqrt(dx * dx + dy * dy);
        if (distance > PLAYER_SPEED) {
            double vx = dx / distance * PLAYER_SPEED;
            double vy = dy / distance * PLAYER_SPEED;
            Move moveX = vx > 0 ? Move.RIGHT : Move.LEFT;
            Move moveY = vy > 0 ? Move.DOWN : Move.UP;
            if (Math.abs(vx) > Math.abs(vy)) {
                if (!blocked(moveX)) {
                    player.x += vx;
                }
                if (!blocked(moveY)) {
                    player.y += vy;
                }
            } else {
                if (!blocked(moveY)) {
                    player.y += vy;
                }
                if (!blocked(moveX)) {
                    player.x += vx;
                }
            }
        } else {
            blocked(Move.NONE);
        }
    }

    private enum Move {
        LEFT, RIGHT, UP, DOWN,
        /** v1 {@code " "}: the place one step right and down. */
        NONE
    }

    /** v1 {@code willCollideWithAnObstacle} for the player: hits a car or a cone, or is stopped by a wall. */
    private boolean blocked(Move move) {
        double nextX = player.x();
        double nextY = player.y();
        switch (move) {
            case LEFT -> nextX -= PLAYER_SPEED;
            case RIGHT -> nextX += PLAYER_SPEED;
            case UP -> nextY -= PLAYER_SPEED;
            case DOWN -> nextY += PLAYER_SPEED;
            case NONE -> {
                nextX += PLAYER_SPEED;
                nextY += PLAYER_SPEED;
            }
        }
        for (int i = 0; i < obstacles.size(); i++) {
            Body obstacle = obstacles.get(i);
            if (obstacle.kind() == Body.Kind.PLAYER || !obstacle.overlaps(nextX, nextY, player.width(), player.height())) {
                continue;
            }
            if (obstacle.kind() == Body.Kind.CAR || obstacle.kind() == Body.Kind.CONE) {
                if (!invincible) {
                    startBlinking();
                    if (obstacle instanceof Car car) {
                        destroy(car);
                    }
                    health--;
                    hits++;
                    speed = START_SPEED;
                    if (health == 0) {
                        flashes.add(new Flash(player, true, frame));
                        obstacles.remove(player);
                        playerShown = false;
                    }
                }
                // Always invincible here: the player drives through.
                return false;
            }
            return true;
        }
        return false;
    }

    private void destroy(Car car) {
        flashes.add(new Flash(car, false, frame));
        cars.remove(car);
        obstacles.remove(car);
    }

    private void startBlinking() {
        invincible = true;
        blinking = true;
        blinkBorn = frame;
        blinkFrames = 0;
        blinkSeconds = 0;
        blink = true;
    }

    /** v1 {@code startTimerInvincible} timer: blinks every 20 frames, ends after 4 v1 "seconds". */
    private void blinkFrame() {
        if (!blinking || frame <= blinkBorn) {
            return;
        }
        if (blinkFrames == 20 || blinkFrames == 40 || blinkFrames == 60) {
            blinkVisible = !blink;
            blink = !blink;
        }
        if (blinkSeconds == 4) {
            invincible = false;
            blinking = false;
            blinkVisible = true;
            return;
        }
        if (blinkFrames == 60) {
            blinkFrames = 0;
            blinkSeconds++;
        }
        blinkFrames++;
    }

    /** Whether the player's car is drawn (it blinks while invincible, and disappears when destroyed). */
    public boolean playerVisible() {
        return playerShown && blinkVisible;
    }

    /** Whether the player's car is still on the road (v1: removed when its last life is lost). */
    public boolean playerOnRoad() {
        return playerShown;
    }

    public Body player() {
        return player;
    }

    /** Walls and barriers, in the v1 drawing order. */
    public List<Body> walls() {
        return Collections.unmodifiableList(walls);
    }

    /** The white line in the middle of the road (not an obstacle). */
    public Body divider() {
        return divider;
    }

    public List<Stripe> topLanes() {
        return Collections.unmodifiableList(topLanes);
    }

    public List<Stripe> bottomLanes() {
        return Collections.unmodifiableList(bottomLanes);
    }

    /** Cars still on the road, oldest first. */
    public List<Car> cars() {
        return Collections.unmodifiableList(cars);
    }

    /** Cone obstacles, oldest first. */
    public List<Stripe> cones() {
        return Collections.unmodifiableList(cones);
    }

    /** Flashes being shown. */
    public List<Flash> flashes() {
        return Collections.unmodifiableList(flashes);
    }

    /** Score shown (v1: refreshed at the 10th frame of each "second"). */
    public int shownScore() {
        return shownScore;
    }

    /** Lives left. */
    public int health() {
        return health;
    }

    public boolean invincible() {
        return invincible;
    }

    /** Hits so far (each one spins the player's car). */
    public int hits() {
        return hits;
    }

    /** Speed of the road. */
    public double speed() {
        return speed;
    }

    /** Whether the race is over (v1 {@code endOfGame}: the flash of the player's car has ended). */
    public boolean over() {
        return over;
    }

    public boolean horizontal() {
        return horizontal;
    }

    /** For tests: puts a car on the road. */
    Car addCar(double x, double y, Car.Direction direction) {
        Car car = new Car(x, y, horizontal ? 125 : 75, horizontal ? 75 : 125, speed, direction, Car.Colour.RED,
            frame);
        obstacles.add(car);
        cars.add(car);
        return car;
    }
}
