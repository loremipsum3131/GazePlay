package net.gazeplay.games.math101.logic;

/** v1 {@code MathOperation}, with its symbol on the blackboard. */
public enum MathOperation {
    PLUS("+"),
    MINUS("-"),
    MULTIPLY("*"),
    DIVIDE("/");

    private final String text;

    MathOperation(String text) {
        this.text = text;
    }

    /** Symbol shown in the formula. */
    public String text() {
        return text;
    }
}
