package net.gazeplay.games.flowerofnumbers.logic;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Test helper: the objects to choose on a petal to make a number (largest values first). */
public final class Making {

    private Making() {
    }

    /** Values of the objects of {@code petal} adding up to {@code target}, at most the petal's capacity. */
    public static List<Integer> values(Petal petal, int target) {
        List<Integer> offered = FlowerLayout.sources(petal).stream().map(FlowerLayout.Source::value)
            .sorted(Comparator.reverseOrder()).toList();
        List<Integer> chosen = new ArrayList<>();
        int left = target;
        while (left > 0) {
            int remaining = left;
            int value = offered.stream().filter(v -> v <= remaining).findFirst()
                .orElseThrow(() -> new IllegalStateException("Cannot make " + target + " on " + petal));
            chosen.add(value);
            left -= value;
        }
        if (chosen.size() > petal.capacity()) {
            throw new IllegalStateException("Cannot make " + target + " on " + petal + " in " + petal.capacity());
        }
        return chosen;
    }
}
