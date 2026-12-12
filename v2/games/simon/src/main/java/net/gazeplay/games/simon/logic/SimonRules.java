package net.gazeplay.games.simon.logic;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.random.RandomGenerator;

/**
 * Rules of Simon, without timing (v1 {@code Simon} and {@code Borne.resetComputerAnimation*}): the computer's
 * sequence, the notes the player has entered, the evaluation of a turn and the end of the game.
 *
 * <ul>
 *   <li>{@link Mode#CLASSIC} and {@link Mode#MULTIPLAYER}: the computer starts with one random pad. Once the
 *       player has entered as many notes as the sequence holds (a wrong note is only noticed then, as in v1),
 *       the turn is right if they match: a random pad is added; otherwise the same sequence is played again.</li>
 *   <li>{@link Mode#COPY} ("Simon copies you"): the sequence starts empty; the player enters the sequence and one
 *       more note of their choice, which is added when the sequence part is right.</li>
 *   <li>Multiplayer: two players take turns on the same sequence; a wrong turn eliminates its player, the other
 *       one goes on alone; the game ends when both are eliminated (never at the note limit, as in v1). Alone, the
 *       game ends as soon as the sequence reaches the variant's note limit (after the successful turn that makes
 *       it that long).</li>
 * </ul>
 */
public final class SimonRules {

    /** How the sequence is built (v1 variants). */
    public enum Mode {
        /** The computer adds a random note after each successful turn. */
        CLASSIC,
        /** The player adds the next note (v1 {@code MODE2}, "Simon copies you"). */
        COPY,
        /** CLASSIC for two players taking turns (v1 {@code MODE3}). */
        MULTIPLAYER
    }

    /**
     * Outcome of a completed turn.
     *
     * @param success  whether the turn was right (v1 shows {@code right.png}, else {@code wrong.png})
     * @param gameOver whether the game ends now
     */
    public record Result(boolean success, boolean gameOver) {
    }

    private final Mode mode;
    private final int noteLimit;
    private final RandomGenerator random;
    /** v1 {@code couleurs}: shuffled in place at each draw, its first pad is taken. */
    private final List<Pad> draws = new ArrayList<>(List.of(Pad.GREEN, Pad.RED, Pad.YELLOW, Pad.BLUE));
    private final List<Pad> computer = new ArrayList<>();
    private final List<Pad> player = new ArrayList<>();
    /** v1 {@code nbNotePlayer}: notes expected from the player in copy mode. */
    private int copyLength = 1;
    private boolean playerOneIn = true;
    private boolean playerTwoIn = true;
    /** v1 {@code turn}: {@code true} while player 1 plays. */
    private boolean playerOneTurn;

    /**
     * Starts a game; except in copy mode, draws the first pad of the sequence (v1 order: after
     * {@link Notes#draw}).
     *
     * @param noteLimit length of the sequence that ends a game alone (v1 {@code nbNoteMax}: 10, 22 or 33)
     */
    public SimonRules(Mode mode, int noteLimit, RandomGenerator random) {
        this.mode = Objects.requireNonNull(mode, "mode");
        this.random = Objects.requireNonNull(random, "random");
        if (noteLimit < 2) {
            throw new IllegalArgumentException("noteLimit must be at least 2: " + noteLimit);
        }
        this.noteLimit = noteLimit;
        this.playerOneTurn = mode == Mode.MULTIPLAYER;
        if (mode != Mode.COPY) {
            addRandomPad();
        }
    }

    /** The sequence the computer plays at its next turn. */
    public List<Pad> sequence() {
        return Collections.unmodifiableList(new ArrayList<>(computer));
    }

    /** Notes the player must enter before the turn is evaluated. */
    public int expectedNotes() {
        return mode == Mode.COPY ? copyLength : computer.size();
    }

    /** Notes entered by the player during the current turn. */
    public int enteredNotes() {
        return player.size();
    }

    /**
     * Records a note entered by the player.
     *
     * @return the outcome once the player has entered {@link #expectedNotes()} notes, otherwise empty
     */
    public Optional<Result> play(Pad pad) {
        player.add(Objects.requireNonNull(pad, "pad"));
        if (player.size() < expectedNotes()) {
            return Optional.empty();
        }
        boolean success = mode == Mode.COPY ? endCopyTurn() : endClassicTurn();
        player.clear();
        boolean over = mode == Mode.MULTIPLAYER ? !playerOneIn && !playerTwoIn : computer.size() == noteLimit;
        return Optional.of(new Result(success, over));
    }

    /**
     * The player whose turn starts (multiplayer): 1 or 2; 0 when nobody is left (v1 then left the label
     * unchanged).
     */
    public int currentPlayer() {
        if (playerOneTurn && playerOneIn) {
            return 1;
        }
        if (!playerOneTurn && playerTwoIn) {
            return 2;
        }
        return 0;
    }

    /** Whether the player ({@code 1} or {@code 2}) is still in the game (multiplayer). */
    public boolean isIn(int playerNumber) {
        return playerNumber == 1 ? playerOneIn : playerTwoIn;
    }

    /** v1 {@code resetComputerAnimationClassic}. */
    private boolean endClassicTurn() {
        boolean success = player.equals(computer);
        if (success) {
            addRandomPad();
        }
        if (mode == Mode.MULTIPLAYER) {
            if (!success) {
                if (playerOneTurn) {
                    playerOneIn = false;
                } else {
                    playerTwoIn = false;
                }
            }
            if (playerOneTurn && playerTwoIn) {
                playerOneTurn = false;
            } else if (!playerOneTurn && playerOneIn) {
                playerOneTurn = true;
            }
        }
        return success;
    }

    /** v1 {@code resetComputerAnimationCopy}. */
    private boolean endCopyTurn() {
        boolean success = computer.isEmpty() || player.subList(0, player.size() - 1).equals(computer);
        if (success) {
            computer.add(player.getLast());
            copyLength++;
        }
        return success;
    }

    /** v1 {@code addNoteToComputerSequence}: shuffles the pads and takes the first. */
    private void addRandomPad() {
        Collections.shuffle(draws, random);
        computer.add(draws.getFirst());
    }
}
