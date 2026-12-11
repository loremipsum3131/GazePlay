package net.gazeplay.games.sprintfinish.logic;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * One level of the race (v1 {@code SprintFinish} between two {@code launch()}): the cat must reach its bowl
 * before a dog touches it. Rules, speeds and collision checks are those of v1, frame by frame: call
 * {@link #frame(long)} once per JavaFX pulse, as v1 ran one {@code AnimationTimer} per animal.
 * <p>
 * Within a frame, the order is v1's: the moving walls (v1 {@code Timeline}s, run by JavaFX before the timers),
 * the gauges of the switches, the cat, each dog, then the 3 s countdown. A lost level is dead: v1 restarted
 * the level at once, and what was left of the old one had no visible effect.
 */
public final class Race {

    /** What ends the level. Called synchronously, as v1 {@code endOfGame}. */
    public interface Listener {
        /** The cat reached its bowl (v1 {@code endOfGame(true)}). */
        void won();

        /** A dog, a moving wall or a closing door caught the cat (v1 {@code endOfGame(false)}). */
        void lost();
    }

    /** v1 cat moved with the arrow keys: speed 10 px per frame. */
    public static final double CAT_KEYBOARD_SPEED = 10;
    /** v1 cat following the pointer: 8 px per frame. */
    public static final double CAT_POINTER_SPEED = 8;
    /** v1 acceleration of the cat moved with the keys, per frame. */
    public static final double CAT_ACCELERATION = 0.6;
    /** v1 {@code slow}: the dogs' speed is multiplied by it while a switch charges. */
    public static final double SWITCH_SLOWDOWN = 0.7;
    /** v1 moving walls: one step every 16 ms. */
    public static final long WALL_STEP_NANOS = 16_000_000L;
    /** v1 {@code initGameTimer(3)}: nothing moves (except the walls) before 3 "seconds" of 62 frames. */
    public static final int COUNTDOWN_SECONDS = 3;
    /** v1 open doors are moved this far beyond the right edge. */
    static final double DOOR_SHIFT = 500;

    static final double CAT_SIZE = 125;
    static final double DOG_SIZE = 125;
    static final double SWITCH_WIDTH = 130;
    static final double SWITCH_HEIGHT = 100;
    static final double BOWL_WIDTH = 120;
    static final double BOWL_HEIGHT = 80;
    static final double BORDER = 50;

    private final boolean pointerCat;
    private final double width;
    private final double height;
    private final long fixationNanos;
    private final KeyLatch latch;
    private final Listener listener;
    private final long wallsStart;

    private final Box cat;
    private final double catSpeed;
    private final Box bowl;
    private final List<Dog> dogs = new ArrayList<>();
    private final List<Switch> switches = new ArrayList<>();
    private final List<Box> walls = new ArrayList<>();
    private final List<MovingWall> movingWalls = new ArrayList<>();
    private final List<Box> borders = new ArrayList<>();
    private final List<Box> obstacles = new ArrayList<>();
    private final List<Switch.Charge> charges = new ArrayList<>();

    private long wallSteps;
    private int countdownFrames;
    private int countdownSeconds;
    private boolean started;
    private boolean ended;
    private boolean lost;

    // Cat moved with the arrow keys (v1 Cat with isACat and no target).
    private double dirX;
    private double dirY;
    private double speedX;
    private double speedY;
    private Direction horizontal;
    private Direction vertical;

    // Cat following the pointer (v1 1x1 target rectangle, at 0,0 until the pointer moves).
    private double targetX;
    private double targetY;

    Race(boolean pointerCat, double width, double height, Duration fixation, KeyLatch latch, Listener listener,
         long now) {
        this.pointerCat = pointerCat;
        this.width = width;
        this.height = height;
        this.fixationNanos = Math.max(1, fixation.toNanos());
        this.latch = Objects.requireNonNull(latch, "latch");
        this.listener = Objects.requireNonNull(listener, "listener");
        this.wallsStart = now;
        this.cat = new Box(Box.Kind.CAT, 0, 0, CAT_SIZE, CAT_SIZE);
        this.catSpeed = pointerCat ? CAT_POINTER_SPEED : CAT_KEYBOARD_SPEED;
        this.bowl = new Box(Box.Kind.BOWL, 1000, 1000, BOWL_WIDTH, BOWL_HEIGHT);
    }

    // ----------------------------------------------------------------------------------------------- building

    void placeCat(double x, double y) {
        cat.moveTo(x, y);
    }

    void placeBowl(double x, double y) {
        bowl.moveTo(x, y);
    }

    void addDog(double x, double y, double speed) {
        dogs.add(new Dog(new Box(Box.Kind.DOG, x, y, DOG_SIZE, DOG_SIZE), speed));
    }

    Switch addSwitch(double x, double y) {
        Switch added = new Switch(new Box(Box.Kind.SWITCH, x, y, SWITCH_WIDTH, SWITCH_HEIGHT));
        switches.add(added);
        return added;
    }

    void addDoor(Switch owner, double x, double y, double doorWidth, double doorHeight) {
        owner.addDoor(new Box(Box.Kind.DOOR, x, y, doorWidth, doorHeight));
    }

    /** v1 {@code createDoorAroundAnObject(gamelle)}: four doors around the bowl, where it is now. */
    void addDoorsAroundBowl(Switch owner) {
        double size = 50;
        double x = bowl.x();
        double y = bowl.y();
        // v1 order: up, left, right, down.
        addDoor(owner, x - size * 2, y - size - size / 2, bowl.width() + size * 3 + size, size);
        addDoor(owner, x - size * 2, y - size / 2, size, bowl.height() + size);
        addDoor(owner, x + bowl.width() + size, y - size / 2, size, bowl.height() + size);
        addDoor(owner, x - size * 2, y + bowl.height() + size / 2, bowl.width() + size * 3 + size, size);
    }

    void addWall(double x, double y, double wallWidth, double wallHeight) {
        walls.add(new Box(Box.Kind.WALL, x, y, wallWidth, wallHeight));
    }

    /** v1 {@code new MovingWall(...)} then {@code animationVertical(getY(), end)} or {@code animationHorizontal}. */
    void addMovingWall(double x, double y, double wallWidth, double wallHeight, double speed, boolean verticalMove,
                       double end) {
        Box box = new Box(Box.Kind.MOVING_WALL, x, y, wallWidth, wallHeight);
        movingWalls.add(new MovingWall(box, speed, verticalMove, verticalMove ? y : x, end));
    }

    /** v1 obstacle order: cat, bowl, each switch and its doors, dogs, walls, moving walls, then the borders. */
    void seal() {
        // v1 initGameBox: transparent borders, 50 px wide (up, down, left, right).
        borders.add(new Box(Box.Kind.BORDER, 0, 0, width, BORDER));
        borders.add(new Box(Box.Kind.BORDER, 0, height - BORDER, width, BORDER));
        borders.add(new Box(Box.Kind.BORDER, 0, 0, BORDER, height));
        borders.add(new Box(Box.Kind.BORDER, width - BORDER, 0, BORDER, height));
        obstacles.add(cat);
        obstacles.add(bowl);
        for (Switch each : switches) {
            obstacles.add(each.button());
            obstacles.addAll(each.doors());
        }
        for (Dog dog : dogs) {
            obstacles.add(dog.box());
        }
        obstacles.addAll(walls);
        for (MovingWall wall : movingWalls) {
            obstacles.add(wall.box());
        }
        obstacles.addAll(borders);
    }

    // ------------------------------------------------------------------------------------------------ reading

    public Box cat() {
        return cat;
    }

    public Box bowl() {
        return bowl;
    }

    public List<Dog> dogs() {
        return Collections.unmodifiableList(dogs);
    }

    public List<Switch> switches() {
        return Collections.unmodifiableList(switches);
    }

    public List<Box> walls() {
        return Collections.unmodifiableList(walls);
    }

    public List<MovingWall> movingWalls() {
        return Collections.unmodifiableList(movingWalls);
    }

    public List<Box> borders() {
        return Collections.unmodifiableList(borders);
    }

    /** Whether the cat follows the pointer (v1 {@code SprintFinishMouse}) rather than the arrow keys. */
    public boolean pointerCat() {
        return pointerCat;
    }

    /** Whether the 3 s countdown is over (v1 {@code gameTimerEnded}). */
    public boolean started() {
        return started;
    }

    /** Whether the level is over, won or lost (v1 {@code endOfLevel}). */
    public boolean ended() {
        return ended;
    }

    /** Whether the cat was caught (the level is then dead and must be replaced). */
    public boolean lost() {
        return lost;
    }

    // ---------------------------------------------------------------------------------------------- the frame

    /** One JavaFX pulse at {@code now} (nanoseconds, {@link System#nanoTime()} time base). */
    public void frame(long now) {
        if (lost) {
            return;
        }
        long due = now > wallsStart ? (now - wallsStart) / WALL_STEP_NANOS : 0;
        long pending = due - wallSteps;
        if (pending > 0) {
            wallSteps = due;
            for (MovingWall wall : movingWalls) {
                for (long i = 0; i < pending && wall.running(); i++) {
                    stepWall(wall);
                    if (lost) {
                        return;
                    }
                }
            }
        }
        for (Switch.Charge charge : new ArrayList<>(charges)) {
            if (charge.running()) {
                fill(charge, now);
                if (lost) {
                    return;
                }
            }
        }
        if (started && !ended) {
            if (pointerCat) {
                chase(cat, catSpeed, targetX, targetY);
            } else {
                moveCatWithKeys();
            }
            if (lost) {
                return;
            }
        }
        for (Dog dog : dogs) {
            if (started && !ended && dog.canMove()) {
                // v1: a dog aims its centre at the top-left corner of the cat.
                chase(dog.box(), dog.speed(), cat.x(), cat.y());
                if (lost) {
                    return;
                }
            }
        }
        countdown();
    }

    /** v1 game timer: a "second" every 62 frames; the race starts at the end of the third. */
    private void countdown() {
        if (countdownFrames <= 60) {
            countdownFrames++;
        } else {
            countdownSeconds++;
            if (countdownSeconds == COUNTDOWN_SECONDS) {
                started = true;
            }
            countdownFrames = 0;
        }
    }

    /** v1 {@code dogMove}: towards the target, the larger component first, each blocked by an obstacle. */
    private void chase(Box mover, double speed, double toX, double toY) {
        double dx = toX - mover.x() - mover.width() / 2;
        double dy = toY - mover.y() - mover.height() / 2;
        double distance = Math.sqrt(dx * dx + dy * dy);
        if (distance > speed) {
            double vx = dx / distance * speed;
            double vy = dy / distance * speed;
            Direction directionX = vx > 0 ? Direction.RIGHT : Direction.LEFT;
            Direction directionY = vy > 0 ? Direction.DOWN : Direction.UP;
            if (Math.abs(vx) > Math.abs(vy)) {
                if (!willCollide(directionX, speed, mover)) {
                    mover.setX(mover.x() + vx);
                }
                if (!willCollide(directionY, speed, mover)) {
                    mover.setY(mover.y() + vy);
                }
            } else {
                if (!willCollide(directionY, speed, mover)) {
                    mover.setY(mover.y() + vy);
                }
                if (!willCollide(directionX, speed, mover)) {
                    mover.setX(mover.x() + vx);
                }
            }
        }
    }

    /** v1 {@code catMove}: accelerates towards the speed of the pressed keys; stops at obstacles. */
    private void moveCatWithKeys() {
        if (dirX == 0 && dirY == 0) {
            return;
        }
        if (vertical == Direction.UP) {
            if (speedY > 0) {
                speedY = -1;
            }
            if (speedY > dirY) {
                speedY -= CAT_ACCELERATION;
            }
        }
        if (vertical == Direction.DOWN) {
            if (speedY < 0) {
                speedY = 1;
            }
            if (speedY < dirY) {
                speedY += CAT_ACCELERATION;
            }
        }
        if (horizontal == Direction.LEFT) {
            if (speedX > 0) {
                speedX = -1;
            }
            if (speedX > dirX) {
                speedX -= CAT_ACCELERATION;
            }
        }
        if (horizontal == Direction.RIGHT) {
            if (speedX < 0) {
                speedX = 1;
            }
            if (speedX < dirX) {
                speedX += CAT_ACCELERATION;
            }
        }
        boolean canMoveVertically = vertical != null && !willCollide(vertical, catSpeed, cat);
        boolean canMoveHorizontally = horizontal != null && !willCollide(horizontal, catSpeed, cat);
        if (canMoveVertically) {
            cat.setY(cat.y() + speedY);
        }
        if (canMoveHorizontally) {
            cat.setX(cat.x() + speedX);
        }
    }

    /** v1 {@code MovingWall} timeline step. */
    private void stepWall(MovingWall wall) {
        if (!wall.canMove()) {
            wall.setRed(false);
            return;
        }
        wall.setRed(true);
        Box box = wall.box();
        if (wall.vertical()) {
            if (wall.forward()) {
                willCollide(Direction.DOWN, wall.speed(), box);
                willCollide(Direction.UP, wall.speed(), box);
            } else {
                willCollide(Direction.UP, wall.speed(), box);
                willCollide(Direction.DOWN, wall.speed(), box);
            }
        } else {
            willCollide(Direction.RIGHT, wall.speed(), box);
            willCollide(Direction.LEFT, wall.speed(), box);
        }
        if (lost) {
            return;
        }
        wall.advance();
    }

    /**
     * v1 {@code willCollideWithAnObstacle}, with its side effects: the cat reaching its bowl wins, a dog moving
     * into the cat or a moving wall touching it loses, a dog touched by a moving wall goes back to its start.
     */
    boolean willCollide(Direction direction, double speed, Box object) {
        if (lost) {
            return true;
        }
        double nextX = object.x();
        double nextY = object.y();
        switch (direction) {
            case LEFT -> nextX -= speed;
            case RIGHT -> nextX += speed;
            case UP -> nextY -= speed;
            case DOWN -> nextY += speed;
        }
        for (Box obstacle : obstacles) {
            if (obstacle == object
                || !Box.overlaps(nextX, nextY, object.width(), object.height(), obstacle)) {
                continue;
            }
            if (obstacle.kind() == Box.Kind.MOVING_WALL) {
                // v1: every moving wall resets positions; the cat touching one loses even after a win.
                if (object == cat) {
                    endOfGame(false);
                    return true;
                }
                for (Dog dog : dogs) {
                    if (dog.box() == object) {
                        dog.backToStart();
                        return true;
                    }
                }
            }
            if (object == cat && obstacle == bowl) {
                if (!ended) {
                    endOfGame(true);
                    return true;
                }
            } else {
                for (Dog dog : dogs) {
                    if (dog.box() == object && obstacle == cat && !ended) {
                        endOfGame(false);
                        return true;
                    }
                }
            }
            // v1: so that a moving wall does not ignore the collisions when the others stand still.
            for (MovingWall wall : movingWalls) {
                if (object == wall.box()) {
                    if (wall.box().overlaps(cat)) {
                        endOfGame(false);
                        return true;
                    }
                    for (Dog dog : dogs) {
                        if (wall.box().overlaps(dog.box())) {
                            dog.backToStart();
                            return true;
                        }
                    }
                }
            }
            return true;
        }
        return false;
    }

    private void endOfGame(boolean win) {
        ended = true;
        if (win) {
            listener.won();
        } else {
            lost = true;
            listener.lost();
        }
    }

    // ------------------------------------------------------------------------------------------------ switches

    /** v1 {@code initTimerInterrupteur}: slows the dogs down and starts filling the gauge. */
    private void startCharge(Switch target, long now) {
        for (Dog dog : dogs) {
            dog.setSpeed(dog.speed() * SWITCH_SLOWDOWN);
        }
        target.setGaugeShown(true);
        target.setProgress(0);
        Switch.Charge charge = new Switch.Charge(target, now);
        target.setCurrent(charge);
        charges.add(charge);
    }

    /** v1 {@code stopTimerInterrupteur}: stops the last charge, hides the gauge, gives the dogs their speed back. */
    private void stopCharge(Switch target) {
        Switch.Charge current = target.current();
        if (current == null) {
            return;
        }
        current.stop();
        charges.remove(current);
        target.setGaugeShown(false);
        target.setProgress(0);
        for (Dog dog : dogs) {
            dog.setSpeed(dog.speed() / SWITCH_SLOWDOWN);
        }
    }

    private void fill(Switch.Charge charge, long now) {
        Switch target = charge.owner();
        double progress = (now - charge.start()) / (double) fixationNanos;
        if (progress < 1) {
            target.setProgress(Math.max(0, progress));
            return;
        }
        charge.stop();
        charges.remove(charge);
        target.setProgress(1);
        charged(target);
    }

    /** v1 {@code onFinished}: opens the doors, or closes them (a door closing on the cat loses). */
    private void charged(Switch target) {
        if (!target.activated()) {
            target.setActivated(true);
            for (Box door : target.doors()) {
                door.setX(door.x() + width + DOOR_SHIFT);
            }
        } else {
            target.setActivated(false);
            for (Box door : target.doors()) {
                door.setX(door.x() - width - DOOR_SHIFT);
                if (door.overlaps(cat)) {
                    endOfGame(false);
                    return;
                }
                for (Dog dog : dogs) {
                    if (door.overlaps(dog.box())) {
                        dog.backToStart();
                    }
                }
            }
        }
        if (pointerCat) {
            stopCharge(target);
        }
    }

    // ------------------------------------------------------------------------------------------------- inputs

    /** v1 {@code GAZE_MOVED} / {@code MOUSE_MOVED}: the point the cat runs to (local coordinates). */
    public void pointerMoved(double x, double y) {
        if (pointerCat) {
            targetX = x;
            targetY = y;
        }
    }

    /** v1 arrow key pressed (cat moved with the keys). Read even during the countdown, as in v1. */
    public void catKeyPressed(Direction direction) {
        if (pointerCat || lost) {
            return;
        }
        switch (direction) {
            case UP -> {
                dirY = -catSpeed;
                vertical = Direction.UP;
            }
            case DOWN -> {
                dirY = catSpeed;
                vertical = Direction.DOWN;
            }
            case LEFT -> {
                dirX = -catSpeed;
                horizontal = Direction.LEFT;
            }
            case RIGHT -> {
                dirX = catSpeed;
                horizontal = Direction.RIGHT;
            }
        }
    }

    /** v1 arrow key released: stops that axis, unless the opposite key took over meanwhile. */
    public void catKeyReleased(Direction direction) {
        if (pointerCat || lost) {
            return;
        }
        switch (direction) {
            case UP, DOWN -> {
                if (vertical != opposite(direction)) {
                    dirY = 0;
                    vertical = null;
                    speedY = 0;
                }
            }
            case LEFT, RIGHT -> {
                if (horizontal != opposite(direction)) {
                    dirX = 0;
                    speedX = 0;
                    horizontal = null;
                }
            }
        }
    }

    private static Direction opposite(Direction direction) {
        return switch (direction) {
            case UP -> Direction.DOWN;
            case DOWN -> Direction.UP;
            case LEFT -> Direction.RIGHT;
            case RIGHT -> Direction.LEFT;
        };
    }

    /** v1 keys A / Z / E pressed (cat following the pointer), once the race has started. */
    public void helperKeyPressed(HelperKey key, long now) {
        if (!pointerCat || lost || !started || ended || latch.held()) {
            return;
        }
        latch.set(true);
        switch (key) {
            case STOP_DOG -> {
                Dog nearest = nearest(dogs, Dog::box);
                if (nearest != null) {
                    nearest.setCanMove(false);
                }
            }
            case SWITCH -> {
                Switch nearest = nearest(switches, Switch::button);
                if (nearest != null) {
                    startCharge(nearest, now);
                }
            }
            case STOP_WALL -> {
                MovingWall nearest = nearest(movingWalls, MovingWall::box);
                if (nearest != null) {
                    nearest.setCanMove(false);
                }
            }
        }
    }

    /** v1 keys A / Z / E released: everything held by that key moves again, the charging switches stop. */
    public void helperKeyReleased(HelperKey key) {
        if (!pointerCat || lost || !started || ended) {
            return;
        }
        latch.set(false);
        switch (key) {
            case STOP_DOG -> dogs.forEach(dog -> dog.setCanMove(true));
            case SWITCH -> {
                for (Switch each : switches) {
                    if (each.charging()) {
                        stopCharge(each);
                    }
                }
            }
            case STOP_WALL -> movingWalls.forEach(wall -> wall.setCanMove(true));
        }
    }

    /** v1 nearest element to the cat (top-left corners; the first one on a tie). */
    private <T> T nearest(List<T> elements, java.util.function.Function<T, Box> boxOf) {
        T nearest = null;
        double min = Double.MAX_VALUE;
        for (T element : elements) {
            double distance = cat.distanceTo(boxOf.apply(element));
            if (distance < min) {
                min = distance;
                nearest = element;
            }
        }
        return nearest;
    }

    /** v1 gaze on a dog (cat moved with the keys): the dog stops while looked at. */
    public void lookAtDog(Dog dog, Look look) {
        if (pointerCat || lost) {
            return;
        }
        if (look == Look.ENTERED) {
            dog.setCanMove(false);
        } else if (look == Look.EXITED) {
            dog.setCanMove(true);
        }
    }

    /** v1 gaze on a moving wall: stops it while looked at; any event after the end of the level stops it. */
    public void lookAtWall(MovingWall wall, Look look) {
        if (lost || !started) {
            return;
        }
        if (ended) {
            wall.stop();
        } else if (!pointerCat) {
            if (look == Look.ENTERED) {
                wall.setCanMove(false);
            } else if (look == Look.EXITED) {
                wall.setCanMove(true);
            }
        }
    }

    /** v1 gaze on the gauge of a switch: charges it while looked at; any event after the end stops it. */
    public void lookAtSwitch(Switch target, Look look, long now) {
        if (lost || !started) {
            return;
        }
        if (ended) {
            stopCharge(target);
        } else if (!pointerCat) {
            if (look == Look.ENTERED) {
                startCharge(target, now);
            } else if (look == Look.EXITED) {
                stopCharge(target);
            }
        }
    }
}
