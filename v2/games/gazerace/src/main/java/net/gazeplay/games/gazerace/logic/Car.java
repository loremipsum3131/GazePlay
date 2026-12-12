package net.gazeplay.games.gazerace.logic;

/** Another car (v1 {@code Car}), going straight at the speed of the road. */
public final class Car extends Body {

    /**
     * v1 directions. In the vertical race, v1 {@code "up"} moves down the screen and {@code "down"} moves up.
     */
    public enum Direction {
        LEFT, RIGHT, UP, DOWN
    }

    /** v1 colours of the light on the cars, shuffled before each car. */
    public enum Colour {
        RED, BROWN, GREEN, YELLOW, MAGENTA
    }

    private final Direction direction;
    private final Colour colour;
    private final long born;
    double speed;

    Car(double x, double y, double width, double height, double speed, Direction direction, Colour colour,
        long born) {
        super(Kind.CAR, x, y, width, height, true);
        this.speed = speed;
        this.direction = direction;
        this.colour = colour;
        this.born = born;
    }

    public Direction direction() {
        return direction;
    }

    public Colour colour() {
        return colour;
    }

    /** v1 {@code moveCar}: once per frame from the frame after its creation. */
    void move(long frame) {
        if (frame <= born) {
            return;
        }
        switch (direction) {
            case LEFT -> x -= speed;
            case RIGHT -> x += speed;
            case DOWN -> y -= speed;
            case UP -> y += speed;
        }
    }
}
