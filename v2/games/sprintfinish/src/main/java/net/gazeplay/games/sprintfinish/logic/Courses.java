package net.gazeplay.games.sprintfinish.logic;

import java.time.Duration;

/** The 17 levels of v1 ({@code SprintFinish.setLevel}), laid out for a game area of the given size. */
public final class Courses {

    /** Number of levels (v1 {@code SprintFinishVariantGenerator}: 1 to 17). */
    public static final int LEVELS = 17;

    private static final double DOG_SPEED = 3.5;

    private Courses() {
    }

    /** v1 after a win: the round statistics are shown when the next level is a multiple of 6. */
    public static boolean roundEndsBefore(int nextLevel) {
        return nextLevel % 6 == 0;
    }

    /**
     * Builds level {@code level} (1 to {@link #LEVELS}; v1 went back to level 1 beyond).
     *
     * @param pointerCat whether the cat follows the pointer (v1 {@code SprintFinishMouse})
     * @param now        current time, {@link System#nanoTime()} base: the moving walls start now
     */
    public static Race build(int level, double w, double h, boolean pointerCat, Duration fixation, KeyLatch latch,
                             Race.Listener listener, long now) {
        Race race = new Race(pointerCat, w, h, fixation, latch, listener, now);
        double dog = DOG_SPEED;
        switch (level >= 1 && level <= LEVELS ? level : 1) {
            case 1 -> {
                race.placeCat(100, 100);
                race.addDog(900, h - 500, dog);
                race.placeBowl(w - 300, h - 200);
            }
            case 2 -> {
                race.placeCat(150, 150);
                race.addDog(800, 600, dog);
                race.addDog(1000, 450, dog);
                race.placeBowl(w - 350, h - 250);
            }
            case 3 -> {
                race.placeCat(150, 150);
                race.addDog(800, 600, dog + 2);
                race.addDog(1000, 450, dog + 2);
                race.placeBowl(w - 350, h - 250);
            }
            case 4 -> {
                race.placeCat(200, 200);
                race.addDog(800, 600, dog);
                race.addDog(1000, 450, dog);
                race.placeBowl(w - 300, h - 600);
                race.addDoorsAroundBowl(race.addSwitch(600, 600));
            }
            case 5 -> {
                race.placeCat(200, 200);
                race.addDog(200, 600, dog);
                race.addDog(1100, 460, dog);
                race.placeBowl(w - 300, h - 650);
                Switch first = race.addSwitch(400, 600);
                race.addDoor(first, w / 2, 0, 50, h);
            }
            case 6 -> {
                race.placeCat(200, 200);
                race.addDog(200, 600, dog);
                race.addDog(1100, 460, dog);
                race.placeBowl(w - 300, h - 400);
                Switch first = race.addSwitch(400, 600);
                race.addDoor(first, w / 2, 0, 50, h);
                race.addDoorsAroundBowl(race.addSwitch(w - 400, h - 900));
            }
            case 7 -> {
                race.placeCat(250, 200);
                race.addDog(1100, 300, dog);
                race.addDog(500, h - 300, dog);
                race.placeBowl(w - 300, h - 200);
                Switch first = race.addSwitch(w - 300, 200);
                race.addDoor(first, 0, h / 2, w, 50);
            }
            case 8 -> {
                race.placeCat(250, 200);
                race.addDog(1100, 300, dog);
                race.addDog(500, h - 300, dog);
                race.placeBowl(w - 300, h - 200);
                Switch first = race.addSwitch(w - 300, 200);
                race.addDoor(first, 0, h / 2, w, 50);
                race.addDoorsAroundBowl(race.addSwitch(300, h - 300));
            }
            case 9 -> {
                race.placeCat(250, 200);
                race.addDog(1100, 300, dog);
                race.addDog(500, h - 300, dog);
                race.placeBowl(w - 300, h - 200);
                race.addWall(w / 2, 0, 50, h / 2 - 100);
                race.addWall(w / 2, h / 2 + 100, 50, h / 2 + 100);
            }
            case 10 -> {
                race.placeCat(250, 200);
                race.addDog(1100, 300, dog);
                race.addDog(500, h - 300, dog);
                race.placeBowl(w - 300, h - 200);
                race.addWall(0, h / 2, w / 2 - 100, 50);
                race.addWall(w / 2 + 100, h / 2, w / 2 + 100, 50);
            }
            case 11 -> {
                race.placeCat(250, 200);
                race.addDog(1100, 300, dog);
                race.addDog(500, h - 300, dog);
                race.placeBowl(w - 300, h - 200);
                race.addWall(w / 2, 0, 50, h / 2 - 100);
                race.addWall(w / 2, h / 2 + 100, 50, h / 2 + 100);
                Switch first = race.addSwitch(200, h - 300);
                race.addDoor(first, w / 2, h / 2 - 100, 50, 200);
                race.addDoorsAroundBowl(race.addSwitch(w - 300, 200));
            }
            case 12 -> {
                race.placeCat(250, 200);
                race.addDog(1100, 300, dog);
                race.addDog(500, h - 300, dog);
                race.placeBowl(w - 300, h - 200);
                race.addWall(0, h / 2, w / 2 - 100, 50);
                race.addWall(w / 2 + 100, h / 2, w / 2 + 100, 50);
                Switch first = race.addSwitch(w - 300, 200);
                race.addDoor(first, w / 2 - 100, h / 2, 200, 50);
                race.addDoorsAroundBowl(race.addSwitch(200, h - 300));
            }
            case 13 -> {
                race.placeCat(250, 200);
                race.addDog(w - 300, h - 500, dog);
                race.placeBowl(w - 300, h - 200);
                race.addMovingWall(w / 2, 50, 50, 200, 5, true, h - 50);
            }
            case 14 -> {
                race.placeCat(250, 200);
                race.addDog(w - 300, h - 500, dog);
                race.placeBowl(w - 300, h - 200);
                race.addMovingWall(w / 2, 50, 50, 200, 5, true, h / 2);
                race.addMovingWall(w / 2, h - 250, 50, 200, 5, true, h / 2);
            }
            case 15 -> {
                race.placeCat(250, 200);
                race.addDog(w - 300, h - 350, dog);
                race.placeBowl(w - 300, h - 200);
                addFourMovingWalls(race, w, h);
            }
            case 16 -> {
                race.placeCat(250, 200);
                race.addDog(w - 300, h - 450, dog);
                race.addDog(250, h - 250, dog);
                race.placeBowl(w - 300, h - 200);
                race.addDoorsAroundBowl(race.addSwitch(w - 350, 200));
                addFourMovingWalls(race, w, h);
            }
            default -> {
                race.placeCat(250, 200);
                race.addDog(w - 600, 250, dog);
                race.addDog(w / 2, h - 250, dog);
                race.placeBowl(w - 300, h - 200);
                race.addDoorsAroundBowl(race.addSwitch(w - 350, 200));
                race.addDoorsAroundBowl(race.addSwitch(250, h - 200));
                race.addMovingWall(50, h / 2, 400, 50, 10, false, w - 50);
            }
        }
        race.seal();
        return race;
    }

    /** Levels 15 and 16. */
    private static void addFourMovingWalls(Race race, double w, double h) {
        race.addMovingWall(w / 2, 50, 50, 200, 5, true, h / 2);
        race.addMovingWall(w / 2, h - 250, 50, 200, 5, true, h / 2);
        race.addMovingWall(50, h / 2, 200, 50, 5, false, w / 2);
        race.addMovingWall(w - 250, h / 2, 200, 50, 5, false, w / 2 + 50);
    }
}
