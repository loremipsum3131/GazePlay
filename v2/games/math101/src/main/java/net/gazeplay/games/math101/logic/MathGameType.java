package net.gazeplay.games.math101.logic;

import java.util.random.RandomGenerator;

/** v1 {@code MathGameType} of the five Math101 games: the operations asked and the background colour. */
public enum MathGameType {
    /** Pastel blue. */
    ADDITION(0xE3E3FF),
    /** Pastel blue. */
    SUBTRACTION(0xE3E3FF),
    /** Pastel green. */
    MULTIPLICATION(0xE3FFE3),
    /** Pastel green. */
    DIVISION(0xE3FFE3),
    /** Pastel red; the four operations. */
    ALL(0xFFE3E3);

    private final int background;

    MathGameType(int background) {
        this.background = background;
    }

    /** Background colour (v1 pastel blue, green or red), as {@code 0xRRGGBB}. */
    public int background() {
        return background;
    }

    /** v1 {@code chooseOperator}: no draw when the game has a single operation. */
    public MathOperation chooseOperation(RandomGenerator random) {
        return switch (this) {
            case ADDITION -> MathOperation.PLUS;
            case SUBTRACTION -> MathOperation.MINUS;
            case MULTIPLICATION -> MathOperation.MULTIPLY;
            case DIVISION -> MathOperation.DIVIDE;
            // v1 order of the operations: +, -, *, /.
            case ALL -> switch (random.nextInt(4)) {
                case 0 -> MathOperation.PLUS;
                case 1 -> MathOperation.MINUS;
                case 2 -> MathOperation.MULTIPLY;
                default -> MathOperation.DIVIDE;
            };
        };
    }
}
