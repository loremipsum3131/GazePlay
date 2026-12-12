package net.gazeplay.games.rushhour.logic;

import java.util.List;

/**
 * The 33 levels of v1, in v1 order ({@code RushHour.setLevel0} to {@code setLevel32}), each car in v1 order:
 * the red car to free first, then the others ({@code new Car(x, y, l, h, color, horizontal, ...)}).
 * Do not edit by hand: regenerate with {@code python3 -I scripts/games/rushhour/gen_levels.py} from the
 * repository root, with the v1 source in .v1 (git worktree add .v1 developMain).
 */
public final class Levels {

    /** Number of levels (v1 {@code numberLevels}). */
    public static final int COUNT = 33;

    private static final List<Level> ALL = List.of(
        // Level 1 (v1 setLevel0)
        new Level(List.of(
            new CarSpec(0, 2, 2, 1, true),
            new CarSpec(0, 1, 2, 1, true),
            new CarSpec(0, 3, 1, 3, false),
            new CarSpec(1, 5, 3, 1, true),
            new CarSpec(3, 1, 1, 3, false))),
        // Level 2 (v1 setLevel1)
        new Level(List.of(
            new CarSpec(1, 2, 2, 1, true),
            new CarSpec(0, 0, 2, 1, true),
            new CarSpec(0, 1, 1, 3, false),
            new CarSpec(3, 0, 1, 3, false),
            new CarSpec(4, 2, 1, 2, false),
            new CarSpec(5, 0, 1, 3, false),
            new CarSpec(4, 4, 2, 1, true),
            new CarSpec(3, 5, 3, 1, true))),
        // Level 3 (v1 setLevel2)
        new Level(List.of(
            new CarSpec(0, 2, 2, 1, true),
            new CarSpec(5, 1, 1, 3, false),
            new CarSpec(4, 0, 2, 1, true),
            new CarSpec(0, 3, 3, 1, true),
            new CarSpec(2, 0, 1, 3, false))),
        // Level 4 (v1 setLevel3)
        new Level(List.of(
            new CarSpec(1, 2, 2, 1, true),
            new CarSpec(3, 1, 1, 3, false),
            new CarSpec(1, 0, 2, 1, true),
            new CarSpec(0, 0, 1, 3, false),
            new CarSpec(0, 3, 1, 2, false),
            new CarSpec(1, 4, 2, 1, true),
            new CarSpec(2, 5, 3, 1, true),
            new CarSpec(5, 3, 1, 3, false))),
        // Level 5 (v1 setLevel4)
        new Level(List.of(
            new CarSpec(0, 2, 2, 1, true),
            new CarSpec(0, 3, 1, 2, false),
            new CarSpec(0, 5, 2, 1, true),
            new CarSpec(1, 0, 1, 2, false),
            new CarSpec(2, 0, 1, 2, false),
            new CarSpec(3, 0, 3, 1, true),
            new CarSpec(3, 1, 3, 1, true),
            new CarSpec(2, 2, 1, 2, false),
            new CarSpec(3, 2, 1, 3, false),
            new CarSpec(5, 2, 1, 2, false),
            new CarSpec(5, 4, 1, 2, false))),
        // Level 6 (v1 setLevel5)
        new Level(List.of(
            new CarSpec(0, 2, 2, 1, true),
            new CarSpec(1, 0, 1, 2, false),
            new CarSpec(2, 0, 2, 1, true),
            new CarSpec(4, 0, 1, 2, false),
            new CarSpec(5, 0, 1, 2, false),
            new CarSpec(2, 1, 1, 2, false),
            new CarSpec(3, 1, 1, 3, false),
            new CarSpec(1, 3, 2, 1, true),
            new CarSpec(4, 3, 2, 1, true),
            new CarSpec(3, 4, 2, 1, true),
            new CarSpec(2, 5, 2, 1, true),
            new CarSpec(5, 4, 1, 2, false))),
        // Level 7 (v1 setLevel6)
        new Level(List.of(
            new CarSpec(2, 2, 2, 1, true),
            new CarSpec(0, 1, 3, 1, true),
            new CarSpec(3, 0, 1, 2, false),
            new CarSpec(4, 0, 2, 1, true),
            new CarSpec(4, 1, 1, 2, false),
            new CarSpec(0, 2, 1, 2, false),
            new CarSpec(1, 3, 2, 1, true),
            new CarSpec(3, 3, 2, 1, true),
            new CarSpec(5, 2, 1, 3, false),
            new CarSpec(0, 4, 2, 1, true),
            new CarSpec(4, 5, 2, 1, true))),
        // Level 8 (v1 setLevel7)
        new Level(List.of(
            new CarSpec(0, 2, 2, 1, true),
            new CarSpec(1, 0, 1, 2, false),
            new CarSpec(2, 0, 2, 1, true),
            new CarSpec(4, 0, 2, 1, true),
            new CarSpec(2, 1, 1, 3, false),
            new CarSpec(3, 1, 3, 1, true),
            new CarSpec(3, 2, 1, 2, false),
            new CarSpec(4, 3, 2, 1, true),
            new CarSpec(0, 4, 1, 2, false),
            new CarSpec(5, 4, 1, 2, false),
            new CarSpec(2, 5, 3, 1, true))),
        // Level 9 (v1 setLevel8)
        new Level(List.of(
            new CarSpec(2, 2, 2, 1, true),
            new CarSpec(0, 0, 1, 2, false),
            new CarSpec(1, 0, 1, 3, false),
            new CarSpec(3, 0, 2, 1, true),
            new CarSpec(4, 1, 1, 3, false),
            new CarSpec(0, 3, 2, 1, true),
            new CarSpec(2, 3, 1, 2, false),
            new CarSpec(3, 4, 2, 1, true),
            new CarSpec(0, 5, 3, 1, true))),
        // Level 10 (v1 setLevel9)
        new Level(List.of(
            new CarSpec(2, 2, 2, 1, true),
            new CarSpec(1, 0, 2, 1, true),
            new CarSpec(1, 1, 2, 1, true),
            new CarSpec(3, 0, 1, 2, false),
            new CarSpec(4, 0, 2, 1, true),
            new CarSpec(4, 1, 1, 2, false),
            new CarSpec(1, 2, 1, 2, false),
            new CarSpec(2, 4, 1, 2, false),
            new CarSpec(0, 5, 2, 1, true),
            new CarSpec(3, 4, 3, 1, true))),
        // Level 11 (v1 setLevel10)
        new Level(List.of(
            new CarSpec(0, 2, 2, 1, true),
            new CarSpec(0, 0, 3, 1, true),
            new CarSpec(3, 0, 1, 2, false),
            new CarSpec(4, 0, 1, 2, false),
            new CarSpec(2, 1, 1, 3, false),
            new CarSpec(1, 3, 1, 3, false),
            new CarSpec(3, 3, 3, 1, true),
            new CarSpec(2, 4, 3, 1, true),
            new CarSpec(2, 5, 3, 1, true),
            new CarSpec(5, 4, 1, 2, false))),
        // Level 12 (v1 setLevel11)
        new Level(List.of(
            new CarSpec(3, 2, 2, 1, true),
            new CarSpec(0, 1, 2, 1, true),
            new CarSpec(2, 1, 2, 1, true),
            new CarSpec(5, 0, 1, 2, false),
            new CarSpec(5, 2, 1, 2, false),
            new CarSpec(2, 2, 1, 2, false),
            new CarSpec(0, 3, 1, 2, false),
            new CarSpec(3, 3, 1, 2, false),
            new CarSpec(2, 4, 1, 2, false),
            new CarSpec(4, 4, 2, 1, true),
            new CarSpec(4, 5, 2, 1, true))),
        // Level 13 (v1 setLevel12)
        new Level(List.of(
            new CarSpec(0, 2, 2, 1, true),
            new CarSpec(0, 0, 1, 2, false),
            new CarSpec(1, 0, 3, 1, true),
            new CarSpec(1, 1, 2, 1, true),
            new CarSpec(4, 0, 1, 3, false),
            new CarSpec(5, 1, 1, 2, false),
            new CarSpec(2, 2, 1, 2, false),
            new CarSpec(1, 3, 1, 2, false),
            new CarSpec(2, 4, 3, 1, true),
            new CarSpec(5, 3, 1, 2, false))),
        // Level 14 (v1 setLevel13)
        new Level(List.of(
            new CarSpec(2, 2, 2, 1, true),
            new CarSpec(1, 1, 1, 2, false),
            new CarSpec(2, 0, 1, 2, false),
            new CarSpec(3, 1, 2, 1, true),
            new CarSpec(5, 1, 1, 2, false),
            new CarSpec(1, 3, 2, 1, true),
            new CarSpec(4, 2, 1, 2, false),
            new CarSpec(0, 4, 3, 1, true),
            new CarSpec(0, 5, 3, 1, true),
            new CarSpec(4, 4, 1, 2, false))),
        // Level 15 (v1 setLevel14)
        new Level(List.of(
            new CarSpec(3, 2, 2, 1, true),
            new CarSpec(0, 0, 2, 1, true),
            new CarSpec(0, 1, 2, 1, true),
            new CarSpec(2, 0, 1, 3, false),
            new CarSpec(4, 0, 2, 1, true),
            new CarSpec(0, 2, 1, 2, false),
            new CarSpec(1, 3, 2, 1, true),
            new CarSpec(3, 3, 2, 1, true),
            new CarSpec(5, 1, 1, 3, false),
            new CarSpec(0, 5, 2, 1, true),
            new CarSpec(4, 4, 2, 1, true),
            new CarSpec(4, 5, 2, 1, true),
            new CarSpec(3, 4, 1, 2, false))),
        // Level 16 (v1 setLevel15)
        new Level(List.of(
            new CarSpec(2, 2, 2, 1, true),
            new CarSpec(0, 0, 2, 1, true),
            new CarSpec(0, 1, 2, 1, true),
            new CarSpec(2, 1, 2, 1, true),
            new CarSpec(4, 0, 1, 3, false),
            new CarSpec(5, 1, 1, 3, false),
            new CarSpec(0, 2, 1, 2, false),
            new CarSpec(1, 2, 1, 3, false),
            new CarSpec(2, 3, 1, 2, false),
            new CarSpec(3, 3, 2, 1, true),
            new CarSpec(0, 4, 1, 2, false),
            new CarSpec(3, 4, 1, 2, false),
            new CarSpec(1, 5, 2, 1, true))),
        // Level 17 (v1 setLevel16)
        new Level(List.of(
            new CarSpec(0, 2, 2, 1, true),
            new CarSpec(2, 0, 3, 1, true),
            new CarSpec(2, 1, 1, 2, false),
            new CarSpec(4, 1, 1, 3, false),
            new CarSpec(5, 2, 1, 2, false),
            new CarSpec(0, 3, 1, 2, false),
            new CarSpec(1, 3, 3, 1, true),
            new CarSpec(2, 4, 1, 2, false),
            new CarSpec(3, 4, 1, 2, false),
            new CarSpec(4, 5, 2, 1, true))),
        // Level 18 (v1 setLevel17)
        new Level(List.of(
            new CarSpec(0, 2, 2, 1, true),
            new CarSpec(0, 0, 1, 2, false),
            new CarSpec(1, 0, 2, 1, true),
            new CarSpec(3, 0, 2, 1, true),
            new CarSpec(4, 1, 2, 1, true),
            new CarSpec(2, 1, 1, 2, false),
            new CarSpec(3, 1, 1, 3, false),
            new CarSpec(4, 2, 1, 3, false),
            new CarSpec(1, 4, 3, 1, true),
            new CarSpec(2, 5, 2, 1, true))),
        // Level 19 (v1 setLevel18)
        new Level(List.of(
            new CarSpec(2, 2, 2, 1, true),
            new CarSpec(0, 1, 1, 2, false),
            new CarSpec(1, 1, 1, 2, false),
            new CarSpec(2, 0, 1, 2, false),
            new CarSpec(3, 0, 2, 1, true),
            new CarSpec(4, 1, 1, 2, false),
            new CarSpec(5, 1, 1, 2, false),
            new CarSpec(0, 4, 3, 1, true),
            new CarSpec(4, 3, 1, 2, false),
            new CarSpec(0, 5, 2, 1, true),
            new CarSpec(2, 5, 2, 1, true))),
        // Level 20 (v1 setLevel19)
        new Level(List.of(
            new CarSpec(0, 2, 2, 1, true),
            new CarSpec(0, 0, 1, 2, false),
            new CarSpec(1, 0, 2, 1, true),
            new CarSpec(1, 1, 2, 1, true),
            new CarSpec(3, 0, 1, 2, false),
            new CarSpec(4, 1, 1, 2, false),
            new CarSpec(5, 1, 1, 2, false),
            new CarSpec(3, 2, 1, 2, false),
            new CarSpec(0, 3, 1, 2, false),
            new CarSpec(1, 3, 2, 1, true),
            new CarSpec(5, 3, 1, 2, false),
            new CarSpec(0, 5, 2, 1, true),
            new CarSpec(2, 4, 1, 2, false),
            new CarSpec(3, 4, 2, 1, true),
            new CarSpec(3, 5, 2, 1, true))),
        // Level 21 (v1 setLevel20)
        new Level(List.of(
            new CarSpec(2, 2, 2, 1, true),
            new CarSpec(0, 0, 1, 3, false),
            new CarSpec(1, 1, 1, 2, false),
            new CarSpec(2, 0, 1, 2, false),
            new CarSpec(3, 1, 2, 1, true),
            new CarSpec(4, 2, 1, 2, false),
            new CarSpec(4, 4, 1, 2, false),
            new CarSpec(5, 2, 1, 3, false),
            new CarSpec(0, 4, 3, 1, true),
            new CarSpec(0, 5, 2, 1, true))),
        // Level 22 (v1 setLevel21)
        new Level(List.of(
            new CarSpec(0, 2, 2, 1, true),
            new CarSpec(0, 0, 3, 1, true),
            new CarSpec(2, 1, 1, 2, false),
            new CarSpec(5, 0, 1, 3, false),
            new CarSpec(0, 3, 1, 3, false),
            new CarSpec(1, 3, 1, 2, false),
            new CarSpec(2, 3, 2, 1, true),
            new CarSpec(2, 4, 2, 1, true),
            new CarSpec(1, 5, 2, 1, true),
            new CarSpec(4, 3, 2, 1, true),
            new CarSpec(4, 4, 2, 1, true),
            new CarSpec(3, 5, 2, 1, true))),
        // Level 23 (v1 setLevel22)
        new Level(List.of(
            new CarSpec(0, 2, 2, 1, true),
            new CarSpec(0, 0, 1, 2, false),
            new CarSpec(2, 0, 1, 2, false),
            new CarSpec(3, 0, 1, 2, false),
            new CarSpec(4, 0, 2, 1, true),
            new CarSpec(4, 1, 2, 1, true),
            new CarSpec(2, 2, 1, 2, false),
            new CarSpec(0, 4, 3, 1, true),
            new CarSpec(1, 5, 2, 1, true),
            new CarSpec(5, 2, 1, 2, false),
            new CarSpec(5, 4, 1, 2, false))),
        // Level 24 (v1 setLevel23)
        new Level(List.of(
            new CarSpec(2, 2, 2, 1, true),
            new CarSpec(0, 0, 1, 2, false),
            new CarSpec(1, 0, 3, 1, true),
            new CarSpec(5, 0, 1, 3, false),
            new CarSpec(4, 1, 1, 3, false),
            new CarSpec(0, 2, 1, 2, false),
            new CarSpec(1, 3, 2, 1, true),
            new CarSpec(0, 5, 2, 1, true),
            new CarSpec(4, 4, 2, 1, true),
            new CarSpec(2, 4, 1, 2, false),
            new CarSpec(3, 3, 1, 3, false))),
        // Level 25 (v1 setLevel24)
        new Level(List.of(
            new CarSpec(0, 2, 2, 1, true),
            new CarSpec(0, 0, 1, 2, false),
            new CarSpec(3, 0, 3, 1, true),
            new CarSpec(2, 1, 3, 1, true),
            new CarSpec(3, 2, 1, 2, false),
            new CarSpec(4, 2, 1, 3, false),
            new CarSpec(0, 3, 3, 1, true),
            new CarSpec(0, 4, 2, 1, true),
            new CarSpec(2, 4, 2, 1, true),
            new CarSpec(5, 1, 1, 2, false),
            new CarSpec(5, 3, 1, 2, false))),
        // Level 26 (v1 setLevel25)
        new Level(List.of(
            new CarSpec(2, 2, 2, 1, true),
            new CarSpec(0, 0, 2, 1, true),
            new CarSpec(2, 0, 1, 2, false),
            new CarSpec(1, 1, 1, 2, false),
            new CarSpec(4, 0, 1, 3, false),
            new CarSpec(2, 3, 1, 2, false),
            new CarSpec(3, 3, 2, 1, true),
            new CarSpec(0, 5, 3, 1, true),
            new CarSpec(3, 4, 1, 2, false),
            new CarSpec(4, 4, 2, 1, true))),
        // Level 27 (v1 setLevel26)
        new Level(List.of(
            new CarSpec(2, 2, 2, 1, true),
            new CarSpec(0, 1, 1, 2, false),
            new CarSpec(1, 0, 1, 3, false),
            new CarSpec(5, 1, 1, 3, false),
            new CarSpec(0, 3, 2, 1, true),
            new CarSpec(0, 4, 1, 2, false),
            new CarSpec(4, 4, 2, 1, true),
            new CarSpec(3, 5, 3, 1, true),
            new CarSpec(2, 3, 1, 3, false),
            new CarSpec(3, 3, 1, 2, false))),
        // Level 28 (v1 setLevel27)
        new Level(List.of(
            new CarSpec(1, 2, 2, 1, true),
            new CarSpec(1, 3, 3, 1, true),
            new CarSpec(4, 1, 2, 1, true),
            new CarSpec(0, 1, 1, 2, false),
            new CarSpec(3, 0, 1, 2, false),
            new CarSpec(4, 2, 1, 3, false),
            new CarSpec(0, 4, 2, 1, true),
            new CarSpec(3, 5, 3, 1, true),
            new CarSpec(2, 4, 1, 2, false))),
        // Level 29 (v1 setLevel28)
        new Level(List.of(
            new CarSpec(3, 2, 2, 1, true),
            new CarSpec(0, 0, 1, 3, false),
            new CarSpec(1, 0, 2, 1, true),
            new CarSpec(2, 1, 1, 2, false),
            new CarSpec(3, 0, 1, 2, false),
            new CarSpec(4, 1, 2, 1, true),
            new CarSpec(5, 2, 1, 2, false),
            new CarSpec(0, 3, 3, 1, true),
            new CarSpec(3, 3, 1, 2, false),
            new CarSpec(4, 4, 2, 1, true),
            new CarSpec(0, 5, 2, 1, true),
            new CarSpec(2, 5, 2, 1, true))),
        // Level 30 (v1 setLevel29)
        new Level(List.of(
            new CarSpec(0, 2, 2, 1, true),
            new CarSpec(0, 0, 1, 2, false),
            new CarSpec(1, 0, 2, 1, true),
            new CarSpec(3, 0, 2, 1, true),
            new CarSpec(5, 0, 1, 2, false),
            new CarSpec(2, 1, 1, 2, false),
            new CarSpec(3, 1, 1, 2, false),
            new CarSpec(1, 3, 2, 1, true),
            new CarSpec(3, 3, 1, 2, false),
            new CarSpec(4, 2, 1, 3, false),
            new CarSpec(0, 4, 3, 1, true),
            new CarSpec(0, 5, 2, 1, true))),
        // Level 31 (v1 setLevel30)
        new Level(List.of(
            new CarSpec(2, 2, 2, 1, true),
            new CarSpec(0, 1, 2, 1, true),
            new CarSpec(1, 3, 3, 1, true),
            new CarSpec(0, 2, 1, 3, false),
            new CarSpec(4, 1, 1, 3, false),
            new CarSpec(5, 1, 1, 2, false),
            new CarSpec(5, 3, 1, 2, false),
            new CarSpec(0, 5, 2, 1, true),
            new CarSpec(2, 4, 1, 2, false),
            new CarSpec(3, 4, 1, 2, false),
            new CarSpec(4, 5, 2, 1, true))),
        // Level 32 (v1 setLevel31)
        new Level(List.of(
            new CarSpec(2, 2, 2, 1, true),
            new CarSpec(1, 0, 2, 1, true),
            new CarSpec(1, 1, 2, 1, true),
            new CarSpec(0, 0, 1, 2, false),
            new CarSpec(4, 0, 2, 1, true),
            new CarSpec(3, 0, 1, 2, false),
            new CarSpec(4, 1, 1, 3, false),
            new CarSpec(5, 1, 1, 3, false),
            new CarSpec(0, 3, 2, 1, true),
            new CarSpec(2, 3, 2, 1, true),
            new CarSpec(2, 4, 1, 2, false),
            new CarSpec(3, 4, 3, 1, true),
            new CarSpec(3, 5, 3, 1, true))),
        // Level 33 (v1 setLevel32)
        new Level(List.of(
            new CarSpec(3, 2, 2, 1, true),
            new CarSpec(0, 0, 1, 2, false),
            new CarSpec(1, 0, 2, 1, true),
            new CarSpec(1, 1, 1, 2, false),
            new CarSpec(2, 1, 1, 2, false),
            new CarSpec(3, 0, 1, 2, false),
            new CarSpec(4, 1, 2, 1, true),
            new CarSpec(5, 2, 1, 2, false),
            new CarSpec(5, 4, 1, 2, false),
            new CarSpec(0, 3, 3, 1, true),
            new CarSpec(0, 4, 2, 1, true))));

    private Levels() {
    }

    /**
     * Level {@code number}, from 1 to {@link #COUNT} (v1 variant number).
     *
     * @throws IllegalArgumentException outside that range
     */
    public static Level level(int number) {
        if (number < 1 || number > COUNT) {
            throw new IllegalArgumentException("No level " + number);
        }
        return ALL.get(number - 1);
    }
}
