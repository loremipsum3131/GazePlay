package net.gazeplay.games.cassebrique.logic;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Rules of the breakout (v1 {@code CasseBrique}): the bar follows the gaze horizontally, the ball bounces on the
 * edges, the bar and the bricks, and each brick it touches breaks. The ball waits on the bar until it is served
 * (v1: 5 s after the start, 1.5 s after a fall). Without JavaFX; one {@link #step()} per frame.
 */
public final class Breakout {

    /** Pixels travelled by the ball per frame once served (v1 {@code speed = 8}). */
    public static final double SPEED = 8;

    /** State of the ball, for its colour. */
    public enum BallState {
        /** Just placed, not stepped yet (v1: a new {@code Circle}, black). */
        NEW,
        /** Waiting on the bar (grey). */
        WAITING,
        /** Moving (red). */
        MOVING
    }

    /** What happened during a step. */
    public record Step(List<Brick> broken, boolean fell, boolean won) {
    }

    private final double width;
    private final double height;
    private final double barWidth;
    private final double barHeight;
    private final double ballSize;
    private final double barY;
    private final List<Brick> bricks = new ArrayList<>();
    private final List<Brick> hardBricks = new ArrayList<>();
    private double barX;
    private double oldBarX;
    private double ballX;
    private double ballY;
    private double rad;
    private double speed;
    private BallState ballState = BallState.NEW;
    private boolean touchBar;
    private boolean touchX;
    private boolean touchY;

    /** A game on an area of {@code width} x {@code height} (v1 {@code launch}). */
    public Breakout(Layout layout, double width, double height) {
        this.width = width;
        this.height = height;
        barWidth = width / 2.5;
        barHeight = height / 35;
        ballSize = height * 0.015;
        barX = width / 2 - barWidth / 2;
        barY = height * 0.92 - barHeight / 2;
        placeBall();
        oldBarX = barX;
        build(layout);
    }

    /** v1 {@code build}: the wall covers the width and the top 80 % of the height; read column by column. */
    private void build(Layout layout) {
        List<String> rows = layout.rows();
        int columns = rows.getFirst().length();
        double brickWidth = width / columns;
        double brickHeight = height * 0.8 / rows.size();
        for (int i = 0; i < columns; i++) {
            for (int j = 0; j < rows.size(); j++) {
                Brick.Colour colour = Layout.colour(rows.get(j).charAt(i));
                if (colour == Brick.Colour.GRAY) {
                    hardBricks.add(new Brick(i * brickWidth, j * brickHeight, brickWidth, brickHeight, colour, true));
                } else if (colour != null) {
                    bricks.add(new Brick(i * brickWidth, j * brickHeight, brickWidth, brickHeight, colour, false));
                }
            }
        }
    }

    /** v1 {@code createball}: above the middle of the bar. */
    private void placeBall() {
        ballX = barX + barWidth / 2;
        ballY = height * 0.85;
        ballState = BallState.NEW;
    }

    /**
     * The gaze (or the mouse) at {@code x}, {@code y}: the bar is centred on {@code x}. As v1, a point exactly in
     * the middle of the area (less than 0.39 pixel away) is ignored: it was what an absent eye tracker reported.
     */
    public void lookAt(double x, double y) {
        double dx = x - width / 2;
        double dy = y - height / 2;
        if (dx * dx + dy * dy > 0.15) {
            barX = x - barWidth / 2;
        }
    }

    /** Serves the ball (v1 {@code startafterdelay}: {@code speed = 8}). */
    public void serve() {
        speed = SPEED;
    }

    /** v1 {@code move}: one frame. */
    public Step step() {
        touchBar = false;
        touchX = false;
        touchY = false;
        boolean fell = false;
        if (speed == 0) {
            ballState = BallState.WAITING;
            ballX = barX + barWidth / 2;
        } else {
            ballState = BallState.MOVING;
        }
        if (ballX + ballSize >= width) {
            touchX = true;
        } else if (ballX - ballSize <= 0) {
            touchX = true;
        }
        if (ballY - ballSize <= 0) {
            touchY = true;
        } else if (ballY >= height) {
            // v1 ballfall
            speed = 0;
            rad = 0;
            placeBall();
            fell = true;
        }
        bounceOnBar();
        List<Brick> broken = new ArrayList<>();
        for (Brick brick : bricks) {
            if (bounce(brick.x(), brick.y(), brick.width(), brick.height())) {
                broken.add(brick);
            }
        }
        for (Brick brick : hardBricks) {
            bounce(brick.x(), brick.y(), brick.width(), brick.height());
        }
        if (touchX) {
            rad = -rad;
        }
        if (touchY) {
            rad = -rad + Math.PI;
        }
        if (touchBar) {
            // v1 radInertiaBarre: the bar's own move bends the bounce.
            double e = 1 - Math.abs(Math.sin(rad));
            double d = (oldBarX - barX) / width;
            rad += e * Math.cbrt(d);
        }
        bricks.removeAll(broken);
        boolean won = bricks.isEmpty();
        ballX += speed * Math.sin(rad);
        ballY += speed * Math.cos(rad);
        oldBarX = barX;
        return new Step(broken, fell, won);
    }

    private void bounceOnBar() {
        if (onLeft(barX, barY, barHeight)) {
            touchX = true;
            touchBar = true;
            ballX = barX - 1.01 * ballSize;
        }
        if (onRight(barX, barY, barWidth, barHeight)) {
            touchX = true;
            touchBar = true;
            ballX = barX + barWidth + 1.01 * ballSize;
        }
        if (onTop(barX, barY, barWidth) || onBottom(barX, barY, barWidth, barHeight)) {
            touchY = true;
            touchBar = true;
        }
    }

    /** v1 {@code bounceWall}: whether the ball touches the brick. */
    private boolean bounce(double x, double y, double w, double h) {
        boolean touch = false;
        if (onLeft(x, y, h) || onRight(x, y, w, h)) {
            touchX = true;
            touch = true;
        }
        if (onTop(x, y, w) || onBottom(x, y, w, h)) {
            touchY = true;
            touch = true;
        }
        return touch;
    }

    private boolean onTop(double x, double y, double w) {
        return ballY + ballSize >= y && ballY - ballSize <= y && ballX + ballSize >= x && ballX - ballSize <= x + w;
    }

    private boolean onBottom(double x, double y, double w, double h) {
        return ballY - ballSize <= y + h && ballY + ballSize >= y + h && ballX + ballSize >= x
            && ballX - ballSize <= x + w;
    }

    private boolean onLeft(double x, double y, double h) {
        return ballX + ballSize >= x && ballX - ballSize <= x && ballY + ballSize >= y && ballY - ballSize <= y + h;
    }

    private boolean onRight(double x, double y, double w, double h) {
        return ballX - ballSize <= x + w && ballX + ballSize >= x + w && ballY + ballSize >= y
            && ballY - ballSize <= y + h;
    }

    /** Bricks still standing (the breakable ones). */
    public List<Brick> bricks() {
        return Collections.unmodifiableList(bricks);
    }

    /** Unbreakable bricks (none in the v1 walls). */
    public List<Brick> hardBricks() {
        return Collections.unmodifiableList(hardBricks);
    }

    public double barX() {
        return barX;
    }

    public double barY() {
        return barY;
    }

    public double barWidth() {
        return barWidth;
    }

    public double barHeight() {
        return barHeight;
    }

    public double ballX() {
        return ballX;
    }

    public double ballY() {
        return ballY;
    }

    /** Radius of the ball. */
    public double ballSize() {
        return ballSize;
    }

    /** Direction of the ball, in radians (0: down). */
    public double direction() {
        return rad;
    }

    public BallState ballState() {
        return ballState;
    }

    /** For tests: puts the ball somewhere with a direction. */
    void throwBall(double x, double y, double direction) {
        ballX = x;
        ballY = y;
        rad = direction;
    }
}
