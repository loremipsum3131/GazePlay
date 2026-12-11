package net.gazeplay.games.magicpotions.logic;

import java.util.List;
import java.util.random.RandomGenerator;

/**
 * Potions a customer can ask for, with the primary colours that make them (v1 {@code PotionMix} and
 * {@code Client.toMix}). The declaration order is the v1 one: it decides which request a random draw gives.
 */
public enum PotionMix {
    RED(Hue.RED),
    YELLOW(Hue.YELLOW),
    BLUE(Hue.BLUE),
    ORANGE(Hue.ORANGE),
    GREEN(Hue.GREEN),
    PURPLE(Hue.PURPLE),
    BLACK(Hue.BLACK);

    private final Hue hue;

    PotionMix(Hue hue) {
        this.hue = hue;
    }

    /** Colour of the requested potion. */
    public Hue hue() {
        return hue;
    }

    /** The primary colours to pour, all of them and only them. */
    public List<Primary> ingredients() {
        return switch (this) {
            case RED -> List.of(Primary.RED);
            case YELLOW -> List.of(Primary.YELLOW);
            case BLUE -> List.of(Primary.BLUE);
            case ORANGE -> List.of(Primary.RED, Primary.YELLOW);
            case GREEN -> List.of(Primary.YELLOW, Primary.BLUE);
            case PURPLE -> List.of(Primary.RED, Primary.BLUE);
            case BLACK -> List.of(Primary.RED, Primary.YELLOW, Primary.BLUE);
        };
    }

    /** v1 {@code getRandomPotionRequest}: one draw among the seven potions. */
    public static PotionMix random(RandomGenerator random) {
        PotionMix[] all = values();
        return all[random.nextInt(all.length)];
    }
}
