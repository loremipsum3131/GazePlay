"""Generates logic/Levels.java (the 33 v1 levels) for the rushhour module.

The v1 game (gazeplay-games, net.gazeplay.games.rushhour.RushHour) hard-codes each level in a method
setLevel0 ... setLevel32: a 6x6 garage, then one `new Car(x, y, l, h, color, horizontal, ...)` per car, the red
one first. This script reads those calls, checks that every level has the shape it expects (so that a level
cannot be silently dropped or altered), and writes the same cars, in the same order, as data.

Run from the repository root, with GAZEPLAY_V1 naming a checkout of GazePlay 1.x (default: .v1, made with
`git worktree add .v1 developMain`):
    python3 -I scripts/games/rushhour/gen_levels.py
"""
import os
import re
import sys

REPO = os.getcwd()
V1 = os.environ.get("GAZEPLAY_V1", os.path.join(REPO, ".v1"))
SOURCE = os.path.join(V1, "gazeplay-games/src/main/java/net/gazeplay/games/rushhour/RushHour.java")
OUT = os.path.join(REPO, "v2/games/rushhour/src/main/java/net/gazeplay/games/rushhour/logic/Levels.java")

METHOD = re.compile(r"(?:private|public) void setLevel(\d+)\(final Pane p, final ProgressIndicator pi\) \{(.*?)\n    \}",
                    re.S)
CAR = re.compile(r"final Car (\w+) = new Car\((\d+), (\d+), (\d+), (\d+), Color\.(\w+), (true|false), "
                 r"size\.getValue\(\), pi, gameContext\);\s*garage\.add\(\1\);\s*p\.getChildren\(\)\.add\(\1\);")


def fail(message):
    sys.exit("gen_levels: " + message)


def parse():
    with open(SOURCE, encoding="utf-8") as f:
        text = f.read()
    levels = {}
    for match in METHOD.finditer(text):
        index, body = int(match.group(1)), match.group(2)
        if "garageWidth = 6;" not in body or "garageHeight = 6;" not in body:
            fail(f"level {index}: the garage is not 6x6")
        if body.count("toWin = ") != 1 or "toWin = red;" not in body:
            fail(f"level {index}: the car to free is not 'red'")
        cars = []
        for car in CAR.finditer(body):
            name, x, y, l, h, color, horizontal = car.groups()
            cars.append((name, int(x), int(y), int(l), int(h), color, horizontal == "true"))
        if body.count("new Car(") != len(cars):
            fail(f"level {index}: a car declaration has an unexpected shape")
        if not cars or cars[0][0] != "red" or cars[0][5] != "RED":
            fail(f"level {index}: the red car is not the first one")
        if any(c[5] != "BROWN" for c in cars[1:]):
            fail(f"level {index}: a car other than the first one is not brown")
        levels[index] = cars
    if sorted(levels) != list(range(33)):
        fail(f"expected setLevel0 to setLevel32, found {sorted(levels)}")
    return [levels[i] for i in range(33)]


def main():
    levels = parse()
    lines = [
        "package net.gazeplay.games.rushhour.logic;",
        "",
        "import java.util.List;",
        "",
        "/**",
        " * The 33 levels of v1, in v1 order ({@code RushHour.setLevel0} to {@code setLevel32}), each car in v1 order:",
        " * the red car to free first, then the others ({@code new Car(x, y, l, h, color, horizontal, ...)}).",
        " * Do not edit by hand: regenerate with {@code python3 -I scripts/games/rushhour/gen_levels.py} from the",
        " * repository root, with the v1 source in .v1 (git worktree add .v1 developMain).",
        " */",
        "public final class Levels {",
        "",
        "    /** Number of levels (v1 {@code numberLevels}). */",
        "    public static final int COUNT = 33;",
        "",
        "    private static final List<Level> ALL = List.of(",
    ]
    entries = []
    for index, cars in enumerate(levels):
        args = ",\n".join(
            f"            new CarSpec({x}, {y}, {l}, {h}, {'true' if horizontal else 'false'})"
            for (_, x, y, l, h, _, horizontal) in cars)
        entries.append(f"        // Level {index + 1} (v1 setLevel{index})\n        new Level(List.of(\n{args}))")
    lines.append(",\n".join(entries) + ");")
    lines += [
        "",
        "    private Levels() {",
        "    }",
        "",
        "    /**",
        "     * Level {@code number}, from 1 to {@link #COUNT} (v1 variant number).",
        "     *",
        "     * @throws IllegalArgumentException outside that range",
        "     */",
        "    public static Level level(int number) {",
        "        if (number < 1 || number > COUNT) {",
        "            throw new IllegalArgumentException(\"No level \" + number);",
        "        }",
        "        return ALL.get(number - 1);",
        "    }",
        "}",
        "",
    ]
    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    with open(OUT, "w", encoding="utf-8") as f:
        f.write("\n".join(lines))
    print(f"{OUT}: {len(levels)} levels, {sum(len(c) for c in levels)} cars")


if __name__ == "__main__":
    main()
