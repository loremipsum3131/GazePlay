package net.gazeplay.games.magicpotions.logic;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * One round: the colours poured into the cauldron for a request (v1 {@code RoundDetails} and the end of
 * {@code Potion.buildEvent}). A round ends at the first wrong colour or when every colour of the request has
 * been poured; nothing is poured afterwards.
 */
public final class Brew {

    /** Result of a pour. */
    public enum Outcome {
        /** Not in the request: the cauldron explodes and the round ends (v1 {@code onWrongPotionSelected}). */
        WRONG,
        /** Every colour of the request is in the cauldron: the round is won (v1 {@code onMixAchieved}). */
        MIXED,
        /** A right colour, others still missing: one more goal to reach (v1 {@code incrementNumberOfGoalsToReach}). */
        MISSING
    }

    private final PotionMix request;
    private final List<Primary> mixture = new ArrayList<>();
    private boolean over;

    public Brew(PotionMix request) {
        this.request = Objects.requireNonNull(request, "request");
    }

    /** What the customer asks for. */
    public PotionMix request() {
        return request;
    }

    /** Whether the round has ended (wrong colour or potion done). */
    public boolean over() {
        return over;
    }

    /** Colours poured so far, in order. */
    public List<Primary> mixture() {
        return List.copyOf(mixture);
    }

    /**
     * Pours {@code colour} into the cauldron.
     *
     * @throws IllegalStateException if the round is over (v1 stopped the pending pours at the end of a round)
     */
    public Outcome pour(Primary colour) {
        Objects.requireNonNull(colour, "colour");
        if (over) {
            throw new IllegalStateException("The round is over");
        }
        mixture.add(colour);
        if (!request.ingredients().contains(colour)) {
            over = true;
            return Outcome.WRONG;
        }
        if (mixture.containsAll(request.ingredients())) {
            over = true;
            return Outcome.MIXED;
        }
        return Outcome.MISSING;
    }

    /**
     * Colour of the cauldron after the last pour, as v1 painted it; empty when v1 left it unchanged (two equal
     * colours, which cannot happen since a potion is poured once).
     * <ul>
     *   <li>nothing poured: white;</li>
     *   <li>one colour: that colour;</li>
     *   <li>two colours: the requested colour if it is made of two colours (even after a wrong pair: the
     *       explosion then removes the cauldron), otherwise their mix: orange, green or purple;</li>
     *   <li>three colours: black.</li>
     * </ul>
     */
    public Optional<Hue> cauldron() {
        return switch (mixture.size()) {
            case 0 -> Optional.of(Hue.WHITE);
            case 1 -> Optional.of(mixture.get(0).hue());
            case 2 -> request.ingredients().size() == 2
                ? Optional.of(request.hue())
                : mix(mixture.get(0), mixture.get(1));
            case 3 -> Optional.of(Hue.BLACK);
            default -> throw new IllegalStateException("More than three pours: " + mixture);
        };
    }

    private static Optional<Hue> mix(Primary first, Primary second) {
        if (pair(first, second, Primary.RED, Primary.YELLOW)) {
            return Optional.of(Hue.ORANGE);
        }
        if (pair(first, second, Primary.BLUE, Primary.YELLOW)) {
            return Optional.of(Hue.GREEN);
        }
        if (pair(first, second, Primary.RED, Primary.BLUE)) {
            return Optional.of(Hue.PURPLE);
        }
        return Optional.empty();
    }

    private static boolean pair(Primary first, Primary second, Primary a, Primary b) {
        return (first == a && second == b) || (first == b && second == a);
    }
}
