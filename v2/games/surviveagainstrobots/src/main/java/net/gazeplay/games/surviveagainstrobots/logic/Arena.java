package net.gazeplay.games.surviveagainstrobots.logic;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * Rules of "Survive against robots" (v1 {@code SurviveAgainstRobots}, {@code Player}, {@code Robot},
 * {@code Bullet}, {@code Bonus}): the player moves with the arrow keys (or towards the point looked at) and shoots
 * the wandering robots; a robot or a robot's bullet that touches the player ends the game. A goal every 3 "seconds"
 * survived and 6 per robot killed; up to 3 robots. v1 counted time in frames (60 per "second") except for the
 * bullets (one step every 16 ms): so does this class, one {@link #frame(long)} per JavaFX frame. Without JavaFX.
 */
public final class Arena {

    /** v1 difficulties: which robots shoot. */
    public enum Difficulty {
        /** No robot shoots. */
        EASY,
        /** One robot in 6 shoots. */
        NORMAL,
        /** One robot in 4 shoots. */
        HARD
    }

    /** v1 {@code robotSpeed}. */
    static final double ROBOT_SPEED = 3;
    /** v1 {@code nbMaxRobot}. */
    static final int MAX_ROBOTS = 3;
    private static final double TOLERANCE = 0.0001;
    private static final double SLOW_FACTOR = 0.5;

    private final double width;
    private final double height;
    private final boolean pointer;
    private final boolean automatic;
    private final Difficulty difficulty;
    private final RandomGenerator random;
    private final List<Box> walls = new ArrayList<>();
    /** v1 {@code obstacles}, in the same order (collisions stop at the first one). */
    private final List<Box> obstacles = new ArrayList<>();
    private final List<Robot> robots = new ArrayList<>();
    private final List<Bullet> bullets = new ArrayList<>();
    private final List<Bonus> bonuses = new ArrayList<>();
    private final List<Bonus> bonusTimers = new ArrayList<>();
    private final List<Flash> flashes = new ArrayList<>();
    private final Player player;
    private double targetX;
    private double targetY;
    private boolean shield;
    private boolean over;
    private long frame;
    private long now;
    private int goals;
    private int reached;
    private String score = "";
    private int raises;
    // v1 timerGame
    private int gameFrames;
    private int gameSeconds;
    private int robotsWanted = 1;
    private int nextRobotScore = 40;

    /**
     * An arena of {@code width} x {@code height}; the player follows the pointer (v1 "Mouse" game) or the arrow
     * keys, and shoots automatically at the nearest robot or ({@code automatic} false) towards the pointer or the
     * direction of the keys.
     */
    public Arena(double width, double height, boolean pointer, boolean automatic, Difficulty difficulty,
                 RandomGenerator random) {
        this.width = width;
        this.height = height;
        this.pointer = pointer;
        this.automatic = automatic;
        this.difficulty = difficulty;
        this.random = random;
        // v1 initGameBox: four transparent walls 50 pixels wide.
        walls.add(new Box(0, 0, width, 50));
        walls.add(new Box(0, height - 50, width, 50));
        walls.add(new Box(0, 0, 50, height));
        walls.add(new Box(width - 50, 0, 50, height));
        obstacles.addAll(walls);
        // v1 startGame
        player = new Player(pointer, random.nextInt(4));
        obstacles.add(player);
    }

    /** The point looked at (v1 {@code target}, at (0, 0) until the pointer moves); only for the pointer game. */
    public void pointAt(double x, double y) {
        targetX = x;
        targetY = y;
    }

    /** v1 {@code KEY_PRESSED} filter (keyboard game). */
    public void keyPressed(Dir key) {
        if (pointer) {
            return;
        }
        switch (key) {
            case LEFT -> {
                player.dirX = -player.speed;
                player.horizontal = Dir.LEFT;
            }
            case RIGHT -> {
                player.dirX = player.speed;
                player.horizontal = Dir.RIGHT;
            }
            case UP -> {
                player.dirY = -player.speed;
                player.vertical = Dir.UP;
            }
            case DOWN -> {
                player.dirY = player.speed;
                player.vertical = Dir.DOWN;
            }
        }
    }

    /** v1 {@code setOnKeyReleased} (keyboard game). */
    public void keyReleased(Dir key) {
        if (pointer) {
            return;
        }
        switch (key) {
            case LEFT, RIGHT -> {
                if (player.horizontal != (key == Dir.LEFT ? Dir.RIGHT : Dir.LEFT)) {
                    player.horizontal = null;
                    player.dirX = 0;
                    player.speedX = 0;
                }
            }
            case UP, DOWN -> {
                if (player.vertical != (key == Dir.UP ? Dir.DOWN : Dir.UP)) {
                    player.vertical = null;
                    player.dirY = 0;
                    player.speedY = 0;
                }
            }
        }
    }

    /**
     * One frame at {@code nowNanos} (frame time): the bullets (v1 timelines run first), then the player, the game
     * timer, the robots, the bonuses and the flashes, as the v1 timers. Returns the goals reached during it.
     */
    public int frame(long nowNanos) {
        if (over) {
            return 0;
        }
        frame++;
        now = nowNanos;
        reached = 0;
        for (Bullet bullet : List.copyOf(bullets)) {
            for (long step = bullet.due(now); step > 0 && bullet.onBoard; step--) {
                moveBullet(bullet);
            }
        }
        bullets.removeIf(bullet -> !bullet.onBoard);
        playerFrame();
        gameFrame();
        for (Robot robot : List.copyOf(robots)) {
            if (robot.runs(frame) && robots.contains(robot)) {
                robotFrame(robot);
            }
        }
        for (Bonus bonus : List.copyOf(bonusTimers)) {
            if (bonus.runs(frame)) {
                bonusFrame(bonus);
            }
        }
        bonusTimers.removeIf(Bonus::stopped);
        for (Flash flash : flashes) {
            if (flash.frame(frame) && flash.player()) {
                over = true; // v1 endOfGame
            }
        }
        flashes.removeIf(Flash::over);
        return reached;
    }

    private void moveBullet(Bullet bullet) {
        if (bullet.direction() != null) {
            switch (bullet.direction()) {
                case UP -> bullet.y -= bullet.speed();
                case DOWN -> bullet.y += bullet.speed();
                case LEFT -> bullet.x -= bullet.speed();
                case RIGHT -> bullet.x += bullet.speed();
            }
            if (collides(bullet, bullet.direction(), bullet.speed())) {
                bullet.onBoard = false;
            }
        } else {
            bullet.x += bullet.stepX();
            bullet.y += bullet.stepY();
            if (collides(bullet, Dir.UP, bullet.speed()) || collides(bullet, Dir.DOWN, bullet.speed())) {
                bullet.onBoard = false;
            }
        }
    }

    /** v1 {@code playerAnimationMovement}. */
    private void playerFrame() {
        if (player.dead) {
            return;
        }
        if (!player.onBoard) {
            player.dead = true;
        }
        if (pointer) {
            movePlayerToTarget();
        } else {
            movePlayerWithKeys();
        }
        if (player.frames == 60 * player.fireRate) {
            player.frames = 0;
        } else if (player.frames == 60) {
            player.frames = 0;
        }
        if (player.frames == 0) {
            if (!pointer && !automatic) {
                shootWithKeys();
            } else if (automatic) {
                Robot nearest = nearestRobot();
                if (nearest != null) {
                    bullets.add(new Bullet(player.x() + player.width() / 2, player.y() + player.height() / 2,
                        player.bulletSpeed, true, nearest.x(), nearest.y(), now));
                }
            } else {
                bullets.add(new Bullet(player.x() + player.width() / 2, player.y() + player.height() / 2,
                    player.bulletSpeed, true, targetX, targetY, now));
                raises++;
            }
        }
        player.frames++;
    }

    /** v1 {@code playerMoveMouse}. */
    private void movePlayerToTarget() {
        double dx = targetX - player.x() - player.width() / 2;
        double dy = targetY - player.y() - player.height() / 2;
        double distance = Math.sqrt(dx * dx + dy * dy);
        if (distance > player.speed) {
            double vx = dx / distance * player.speed;
            double vy = dy / distance * player.speed;
            Dir moveX = vx > 0 ? Dir.RIGHT : Dir.LEFT;
            Dir moveY = vy > 0 ? Dir.DOWN : Dir.UP;
            if (Math.abs(vx) > Math.abs(vy)) {
                if (!collides(player, moveX, player.speed)) {
                    player.x += vx;
                }
                if (!collides(player, moveY, player.speed)) {
                    player.y += vy;
                }
            } else {
                if (!collides(player, moveY, player.speed)) {
                    player.y += vy;
                }
                if (!collides(player, moveX, player.speed)) {
                    player.x += vx;
                }
            }
        }
    }

    /** v1 {@code playerMove}: accelerates up to its speed, diagonals at 70.7 %. */
    private void movePlayerWithKeys() {
        if (player.dirX == 0 && player.dirY == 0) {
            return;
        }
        if (player.vertical == Dir.UP) {
            if (player.speedY > 0) {
                player.speedY = -1;
            }
            if (player.speedY > player.dirY) {
                player.speedY -= Player.ACCELERATION;
            }
        }
        if (player.vertical == Dir.DOWN) {
            if (player.speedY < 0) {
                player.speedY = 1;
            }
            if (player.speedY < player.dirY) {
                player.speedY += Player.ACCELERATION;
            }
        }
        if (player.horizontal == Dir.LEFT) {
            if (player.speedX > 0) {
                player.speedX = -1;
            }
            if (player.speedX > player.dirX) {
                player.speedX -= Player.ACCELERATION;
            }
        }
        if (player.horizontal == Dir.RIGHT) {
            if (player.speedX < 0) {
                player.speedX = 1;
            }
            if (player.speedX < player.dirX) {
                player.speedX += Player.ACCELERATION;
            }
        }
        if (player.horizontal != null && player.vertical != null) {
            double factor = 1 / Math.sqrt(2);
            player.speedX = (player.speedX > 0 ? player.speed : -player.speed) * factor;
            player.speedY = (player.speedY > 0 ? player.speed : -player.speed) * factor;
        }
        boolean vertically = player.vertical != null && !collides(player, player.vertical, player.speed);
        boolean horizontally = player.horizontal != null && !collides(player, player.horizontal, player.speed);
        if (horizontally) {
            player.x += player.speedX;
        }
        if (vertically) {
            player.y += player.speedY;
        }
    }

    /** v1 {@code automaticShoot}: from the side the player goes to. */
    private void shootWithKeys() {
        if (player.horizontal != null) {
            double x = player.horizontal == Dir.LEFT ? player.x() : player.x() + player.width();
            bullets.add(new Bullet(x, player.y() + player.height() / 2, player.bulletSpeed, true, player.horizontal,
                now));
        } else if (player.vertical != null) {
            double y = player.vertical == Dir.UP ? player.y() : player.y() + player.height();
            bullets.add(new Bullet(player.x() + player.width() / 2, y, player.bulletSpeed, true, player.vertical,
                now));
        }
    }

    /** v1 {@code getNearestRobotFromPlayer}: by their top-left corners. */
    private Robot nearestRobot() {
        Robot nearest = null;
        double min = Double.MAX_VALUE;
        for (Robot robot : robots) {
            double dx = robot.x() - player.x();
            double dy = robot.y() - player.y();
            double distance = Math.sqrt(dx * dx + dy * dy);
            if (distance < min) {
                min = distance;
                nearest = robot;
            }
        }
        return nearest;
    }

    /** v1 {@code timerGame}. */
    private void gameFrame() {
        gameFrames++;
        if (gameFrames == 60) {
            gameFrames = 0;
            gameSeconds++;
            if (gameSeconds % 3 == 0) {
                goal(1);
            }
            if (robots.size() < robotsWanted) {
                addRobot();
            }
        }
        if (gameFrames == 10) {
            score = String.valueOf(goals);
        }
        if (goals > nextRobotScore) {
            if (robotsWanted < MAX_ROBOTS) {
                robotsWanted++;
            }
            nextRobotScore += 40;
        }
    }

    private void goal(int count) {
        goals += count;
        reached += count;
    }

    /** v1 {@code createRobot}: tried again until it is away from the player and touches nothing. */
    private void addRobot() {
        while (true) {
            double x = random.nextDouble(200, width - 200);
            double y = random.nextDouble(200, height - 200);
            Box zone = new Box(player.x() - 200, player.y() - 200, 600, 600);
            if (zone.overlaps(x, y, 100, 100) || touchesAnObstacle(x, y)) {
                continue;
            }
            int draw = switch (difficulty) {
                case EASY -> 0;
                case NORMAL -> random.nextInt(0, 6);
                case HARD -> random.nextInt(0, 4);
            };
            Robot robot = new Robot(x, y, ROBOT_SPEED, draw == 2, frame);
            robots.add(robot);
            obstacles.add(robot);
            return;
        }
    }

    private boolean touchesAnObstacle(double x, double y) {
        for (Box obstacle : obstacles) {
            if (obstacle.overlaps(x, y, 100, 100)) {
                return true;
            }
        }
        return false;
    }

    /** v1 {@code robotAnimation}. */
    private void robotFrame(Robot robot) {
        boolean destroyed = !robot.onBoard;
        if (!destroyed) {
            moveRobot(robot);
        }
        if (robot.frames == 120) {
            if (!destroyed) {
                newDirection(robot);
            }
            robot.frames = 0;
        }
        robot.frames++;
        robot.shotFrames++;
        if (!destroyed && robot.shooter()) {
            if (robot.shotFrames == Robot.SHOT_FRAMES) {
                robot.shotFrames = 0;
            }
            if (robot.shotFrames == 0) {
                bullets.add(new Bullet(robot.x() + robot.width() / 2, robot.y() + robot.height() / 2,
                    Robot.BULLET_SPEED, false, player.x(), player.y(), now));
            }
        }
    }

    /** v1 {@code moveRobot}: a blocked robot turns back (a robot without direction takes left or up). */
    private void moveRobot(Robot robot) {
        if (robot.horizontal == null && robot.vertical == null) {
            newDirection(robot);
        }
        double speed = robot.speed;
        double dirX = robot.horizontal == Dir.LEFT ? -speed : robot.horizontal == Dir.RIGHT ? speed : 0;
        double dirY = robot.vertical == Dir.UP ? -speed : robot.vertical == Dir.DOWN ? speed : 0;
        if (robot.horizontal != null && robot.vertical != null) {
            double factor = 1 / Math.sqrt(2);
            dirX = (dirX > 0 ? speed : -speed) * factor;
            dirY = (dirY > 0 ? speed : -speed) * factor;
        }
        boolean vertically = robot.vertical != null && !collides(robot, robot.vertical, speed);
        boolean horizontally = robot.horizontal != null && !collides(robot, robot.horizontal, speed);
        if (horizontally) {
            robot.x += dirX;
        } else {
            robot.horizontal = robot.horizontal == Dir.LEFT ? Dir.RIGHT : Dir.LEFT;
        }
        if (vertically) {
            robot.y += dirY;
        } else {
            robot.vertical = robot.vertical == Dir.UP ? Dir.DOWN : Dir.UP;
        }
    }

    /** v1 {@code generateDirection}: each axis left / right / none, up / down / none. */
    private void newDirection(Robot robot) {
        int horizontal = random.nextInt(0, 3);
        int vertical = random.nextInt(0, 3);
        robot.horizontal = horizontal == 1 ? Dir.LEFT : horizontal == 2 ? Dir.RIGHT : null;
        robot.vertical = vertical == 1 ? Dir.UP : vertical == 2 ? Dir.DOWN : null;
    }

    /**
     * v1 {@code willCollideWithAnObstacle}: whether {@code object}, one step of {@code speed} towards {@code dir},
     * would touch an obstacle, with the effects of the touch (kills, bonuses picked up).
     */
    private boolean collides(Box object, Dir dir, double speed) {
        double nextX = object.x();
        double nextY = object.y();
        switch (dir) {
            case LEFT -> nextX -= speed;
            case RIGHT -> nextX += speed;
            case UP -> nextY -= speed;
            case DOWN -> nextY += speed;
        }
        for (int i = 0; i < obstacles.size(); i++) {
            Box obstacle = obstacles.get(i);
            if (obstacle.equals(object) || !obstacle.overlaps(nextX, nextY, object.width(), object.height())) {
                continue;
            }
            if (object instanceof Bullet bullet) {
                if (obstacle instanceof Player && bullet.fromPlayer()) {
                    continue;
                } else if (!bullet.fromPlayer() && obstacle instanceof Robot) {
                    continue;
                } else {
                    bullet.onBoard = false;
                }
                if (bullet.fromPlayer()) {
                    if (obstacle instanceof Robot robot) {
                        kill(robot);
                    }
                    if (obstacle instanceof Bonus bonus) {
                        bonus.picked = true;
                    }
                }
                if (obstacle instanceof Player && !shield && !bullet.fromPlayer()) {
                    kill(player);
                }
            }
            if ((object instanceof Robot || obstacle instanceof Robot)
                && (obstacle instanceof Player || object instanceof Player) && !shield) {
                kill(player);
            }
            if (object instanceof Player && obstacle instanceof Bonus bonus) {
                bonus.picked = true;
            }
            return true;
        }
        return false;
    }

    /** v1 {@code playDeathAnimation}: a flash in its place; a robot may leave a bonus and gives 6 goals. */
    private void kill(Box box) {
        flashes.add(new Flash(box, box instanceof Player, frame));
        box.onBoard = false;
        if (box instanceof Robot robot) {
            // v1 onRobotKilled
            if (random.nextInt(0, 6) == 1) {
                Bonus bonus = new Bonus(robot.x(), robot.y(), switch (random.nextInt(3)) {
                    case 0 -> Bonus.Kind.FIRERATE;
                    case 1 -> Bonus.Kind.SHIELD;
                    default -> Bonus.Kind.SLOW;
                }, frame);
                obstacles.add(bonus);
                bonuses.add(bonus);
                bonusTimers.add(bonus);
            }
            obstacles.remove(robot);
            robots.remove(robot);
            goal(6);
        } else if (box instanceof Player) {
            obstacles.remove(player);
        }
    }

    /** v1 bonus timer. */
    private void bonusFrame(Bonus bonus) {
        if (bonus.frames == 60) {
            bonus.frames = 0;
            if (bonus.countdown) {
                // v1 updateTimerLabel
                int left = Bonus.DURATION - bonus.seconds - 1;
                if (left == 0) {
                    bonus.hud = false;
                } else {
                    bonus.hudText = String.valueOf(left);
                }
            }
            bonus.seconds++;
        }
        bonus.frames++;
        if (bonus.picked && !bonus.stopped) {
            applyEffect(bonus.kind());
        }
        if (bonus.seconds == Bonus.DURATION) {
            bonus.stopped = true;
        }
        if (bonus.frames % 20 == 0 && bonus.seconds >= Bonus.DURATION - 4) {
            bonus.switchSprite = !bonus.switchSprite;
            bonus.shown = !bonus.switchSprite;
        }
        if (bonus.picked) {
            removeBonus(bonus);
            if (!bonus.reset) {
                bonus.reset = true;
                bonus.seconds = 0;
                // v1 showBonusTimer: replaces the countdown of the same kind
                for (Bonus other : bonusTimers) {
                    if (other.kind() == bonus.kind()) {
                        other.hud = false;
                    }
                }
                bonus.hud = true;
                bonus.countdown = true;
            }
        }
        if (bonus.stopped) {
            removeEffect(bonus.kind());
            removeBonus(bonus);
        }
    }

    private void removeBonus(Bonus bonus) {
        bonus.onBoard = false;
        obstacles.remove(bonus);
        bonuses.remove(bonus);
    }

    /** v1 {@code applySlow}, {@code applyFireRate}, {@code applyShield}: at each frame while the effect lasts. */
    private void applyEffect(Bonus.Kind kind) {
        switch (kind) {
            case SLOW -> {
                for (Robot robot : robots) {
                    if (Math.abs(robot.speed - ROBOT_SPEED) < TOLERANCE) {
                        robot.speed = robot.speed * SLOW_FACTOR;
                    }
                }
            }
            case FIRERATE -> {
                if (Math.abs(Player.FIRE_RATE - player.fireRate) < TOLERANCE) {
                    player.fireRate = Player.FAST_FIRE_RATE;
                }
            }
            case SHIELD -> shield = true;
        }
    }

    /** v1 {@code removeBonusEffect}, also when a bonus nobody picked goes away. */
    private void removeEffect(Bonus.Kind kind) {
        switch (kind) {
            case SLOW -> {
                for (Robot robot : robots) {
                    if (Math.abs(robot.speed - ROBOT_SPEED) > TOLERANCE) {
                        robot.speed = robot.speed / SLOW_FACTOR;
                    }
                }
            }
            case FIRERATE -> {
                if (Math.abs(Player.FIRE_RATE - player.fireRate) > TOLERANCE) {
                    player.fireRate = Player.FIRE_RATE;
                }
            }
            case SHIELD -> shield = false;
        }
    }

    public Player player() {
        return player;
    }

    /** The four (transparent) walls. */
    public List<Box> walls() {
        return Collections.unmodifiableList(walls);
    }

    public List<Robot> robots() {
        return Collections.unmodifiableList(robots);
    }

    public List<Bullet> bullets() {
        return Collections.unmodifiableList(bullets);
    }

    /** Bonuses lying in the arena. */
    public List<Bonus> bonuses() {
        return Collections.unmodifiableList(bonuses);
    }

    /** Bonuses whose timer runs (lying, or picked and in effect). */
    public List<Bonus> activeBonuses() {
        return Collections.unmodifiableList(bonusTimers);
    }

    public List<Flash> flashes() {
        return Collections.unmodifiableList(flashes);
    }

    /** Score shown after "Score : " (v1: empty at first, refreshed at the 10th frame of each "second"). */
    public String score() {
        return score;
    }

    /** Times the player's picture was brought to the front (v1: at each shot towards the pointer). */
    public int raises() {
        return raises;
    }

    public boolean shield() {
        return shield;
    }

    public int goals() {
        return goals;
    }

    /** v1 {@code endOfGame}: the flash of the player has ended. */
    public boolean over() {
        return over;
    }

    /** For tests: puts a robot in the arena. */
    Robot addRobot(double x, double y, boolean shooter) {
        Robot robot = new Robot(x, y, ROBOT_SPEED, shooter, frame);
        robots.add(robot);
        obstacles.add(robot);
        return robot;
    }

    /** For tests: puts a bonus in the arena. */
    Bonus addBonus(double x, double y, Bonus.Kind kind) {
        Bonus bonus = new Bonus(x, y, kind, frame);
        obstacles.add(bonus);
        bonuses.add(bonus);
        bonusTimers.add(bonus);
        return bonus;
    }

    /** For tests: moves the player. */
    void placePlayer(double x, double y) {
        player.x = x;
        player.y = y;
    }
}
