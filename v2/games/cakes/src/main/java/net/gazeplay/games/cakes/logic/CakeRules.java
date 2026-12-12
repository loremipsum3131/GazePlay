package net.gazeplay.games.cakes.logic;

import java.util.Arrays;
import java.util.random.RandomGenerator;

/**
 * Rules of v1 {@code CakeFactory}: the player builds a cake (one floor, or three) like the model. Each floor has a
 * base (4 choices), an icing (5), sweets (3) and, on the top floor only in the three-floor variants, a decoration
 * (2). Values are 1-based (picture {@code <layer><value>.png}); -1 means "not chosen", and a new floor starts with
 * base 1.
 */
public final class CakeRules {

    /** Floors of the three-floor variants. */
    public static final int FLOORS = 3;
    /** Layers of a floor: base, icing, sweets, decoration. */
    public static final int LAYERS = 4;
    /** Number of choices of each layer. */
    private static final int[] CHOICES = {4, 5, 3, 2};

    /** Result of a comparison with the model. */
    public record Check(boolean win, boolean currentOk) {
    }

    private final boolean oneFloor;
    private final int[][] layers = new int[FLOORS][LAYERS];
    /** Kept between rounds as in v1: the cells a variant never draws stay 0. */
    private final int[][] model = new int[FLOORS][LAYERS];

    public CakeRules(boolean oneFloor) {
        this.oneFloor = oneFloor;
    }

    /** v1 {@code launch}: nothing chosen yet. */
    public void clearLayers() {
        for (int[] floor : layers) {
            Arrays.fill(floor, -1);
        }
    }

    /** v1 {@code generateRandomCake}: a new model, drawn in the v1 order. */
    public void newModel(RandomGenerator random) {
        if (oneFloor) {
            for (int layer = 0; layer < LAYERS; layer++) {
                model[0][layer] = 1 + random.nextInt(CHOICES[layer]);
            }
        } else {
            for (int floor = 0; floor < FLOORS; floor++) {
                for (int layer = 0; layer < 3; layer++) {
                    model[floor][layer] = 1 + random.nextInt(CHOICES[layer]);
                }
            }
            model[2][3] = 1 + random.nextInt(CHOICES[3]);
        }
    }

    /** Number of choices of {@code layer} (base 4, icing 5, sweets 3, decoration 2). */
    public static int choices(int layer) {
        return CHOICES[layer];
    }

    public void set(int floor, int layer, int value) {
        layers[floor][layer] = value;
    }

    public int layer(int floor, int layer) {
        return layers[floor][layer];
    }

    public int model(int floor, int layer) {
        return model[floor][layer];
    }

    /**
     * v1 {@code winButton}: the cake is won when every compared layer equals the model (floor 0 with its
     * decoration for one floor; base, icing and sweets of the three floors and the top decoration otherwise);
     * the current floor is fine when floor {@code current} matches.
     */
    public Check check(int current) {
        boolean win = true;
        boolean currentOk = true;
        if (oneFloor) {
            for (int layer = 0; layer < LAYERS; layer++) {
                if (layers[0][layer] != model[0][layer]) {
                    win = false;
                    currentOk &= current != 0;
                }
            }
        } else {
            for (int floor = 0; floor < FLOORS; floor++) {
                for (int layer = 0; layer < 3; layer++) {
                    if (layers[floor][layer] != model[floor][layer]) {
                        win = false;
                        currentOk &= floor != current;
                    }
                }
            }
            if (layers[2][3] != model[2][3]) {
                win = false;
                currentOk &= current != 2;
            }
        }
        return new Check(win, currentOk);
    }

    /**
     * v1 {@code checkGoodAnswer}, counted as goals when a cake is finished or the game is left: base, icing and
     * sweets of the three floors and the top decoration that equal the model (whatever the variant, as in v1).
     */
    public int goodAnswers() {
        int good = 0;
        for (int floor = 0; floor < FLOORS; floor++) {
            for (int layer = 0; layer < 3; layer++) {
                if (layers[floor][layer] == model[floor][layer]) {
                    good++;
                }
            }
        }
        if (layers[2][3] == model[2][3]) {
            good++;
        }
        return good;
    }
}
