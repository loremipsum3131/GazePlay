package net.gazeplay.games.labyrinth.logic;

import java.util.List;
import java.util.random.RandomGenerator;

/**
 * The animals of the "other characters" variants (v1 {@code Mouse.getRandomCaractere}: 17 pictures of
 * {@code data/common/default/images/noBackGround}, one drawn at random per game).
 */
public final class Characters {

    /** v1 choices 0 to 16, in order. */
    public static final List<String> ALL = List.of("bear", "chouette", "crabe", "dog", "ecureuil", "elephant", "fox",
        "giraffe", "herisson", "hippo", "lion", "meduse", "poulpe", "renard", "snake", "tortue", "turtle");

    private Characters() {
    }

    /** One of the animals, uniformly (v1 {@code nextInt(17)}). */
    public static String draw(RandomGenerator random) {
        return ALL.get(random.nextInt(ALL.size()));
    }
}
