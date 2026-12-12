package net.gazeplay.games.math101.logic;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * A question of v1 {@code Math101}: a formula with numbers from 0 to {@code max}, and three cards, one of them
 * (drawn at random) holding the answer. Draws are made in the v1 order: the numbers, the operation, the place of
 * the answer, then the wrong values card by card.
 *
 * @param number1 first number
 * @param number2 second number
 * @param operation operation
 * @param answer  correct answer
 * @param winner  index of the card holding the answer (0 to 2)
 * @param values  value of each card
 */
public record Question(int number1, int number2, MathOperation operation, int answer, int winner, List<Integer> values) {

    /** Cards of a question. */
    public static final int CARDS = 3;

    public Question {
        values = List.copyOf(values);
    }

    /** v1 {@code createFormulaString}. */
    public String formula() {
        return number1 + " " + operation.text() + " " + number2 + " = ? ";
    }

    /** v1 {@code generateRandomFormula}, then {@code createCards}. */
    public static Question draw(MathGameType type, int max, RandomGenerator random) {
        int number1 = random.nextInt(max + 1);
        int number2 = random.nextInt(max + 1);
        MathOperation operation = type.chooseOperation(random);
        int answer;
        switch (operation) {
            case PLUS -> answer = number1 + number2;
            case MULTIPLY -> answer = number1 * number2;
            case MINUS -> {
                if (number2 > number1) {
                    int swap = number2;
                    number2 = number1;
                    number1 = swap;
                }
                answer = number1 - number2;
            }
            case DIVIDE -> {
                // v1 also drew again for "x / 0" only inside the loop: a first draw "x / 0" made v1 fail
                // (division by zero) and the game stopped; here it is drawn again.
                while (number2 == 0 || number1 % number2 != 0) {
                    number1 = random.nextInt(max + 1);
                    number2 = random.nextInt(max + 1);
                    if (number2 > number1) {
                        int swap = number2;
                        number2 = number1;
                        number1 = swap;
                    }
                    if (number2 == 0) {
                        int swap = number2;
                        number2 = number1;
                        number1 = swap;
                    }
                }
                answer = number1 / number2;
            }
            default -> throw new IllegalStateException("Unknown operation " + operation);
        }
        int winner = random.nextInt(CARDS);
        List<Integer> values = new ArrayList<>();
        List<Integer> used = new ArrayList<>();
        used.add(answer);
        for (int card = 0; card < CARDS; card++) {
            if (card == winner) {
                values.add(answer);
            } else {
                int value = answer;
                while (value == answer || used.contains(value)) {
                    boolean large = (operation == MathOperation.MULTIPLY || operation == MathOperation.DIVIDE)
                        && answer > max;
                    value = random.nextInt(large ? 2 * answer : 2 * max);
                }
                used.add(value);
                values.add(value);
            }
        }
        return new Question(number1, number2, operation, answer, winner, values);
    }
}
