package net.gazeplay.games.memory.logic;

/**
 * Rules of one round (v1 {@code MemoryCard} event handler and {@code Memory}), without JavaFX. The view reports
 * the gaze ({@link #entered}, {@link #exited}), the end of a card's gauge ({@link #fixationCompleted}) and the end of
 * the display of a pair ({@link #pairShown}); the round answers through its {@link View}.
 * <p>
 * v1 behaviour kept as is:
 * <ul>
 *   <li>a card starts its gauge when the gaze enters it, unless it is face up or two cards are face up (the pair
 *       being shown): a gaze entering then is ignored, and the card only reacts after the gaze has left and come
 *       back;</li>
 *   <li>leaving a face-down card stops its gauge, except while two cards are face up (the exit is ignored);</li>
 *   <li>the second card of a pair is compared at once in the open variant, after {@link #pairShown} (1 s) in the
 *       hidden one; during that time no other card can be chosen;</li>
 *   <li>after a mismatch, if the gaze has stayed on the second card since it was chosen, a new gauge starts on it
 *       at once, which makes it the first card of the next try.</li>
 * </ul>
 */
public final class MemoryRound {

    /** What the round asks the screen to do. */
    public interface View {

        /** Shows the empty gauge of {@code card} and fills it over the fixation length. */
        void startGauge(int card);

        /** Stops and hides the gauge of {@code card}. */
        void stopGauge(int card);

        /**
         * {@code card} is the first card of a try: face up (hidden variant), gauge full and half visible (open
         * variant) or hidden (hidden variant).
         */
        void firstCardChosen(int card);

        /** {@code card} is the second card of a try: face up, gauge hidden. */
        void secondCardChosen(int card);

        /** Hidden variant: shows the pair for a while, then calls {@link #pairShown}. */
        void showPair(int secondCard);

        /** {@code card} goes back to its unchosen state: gauge hidden, face down in the hidden variant. */
        void cardReleased(int card);

        /** A pair is found: one goal, then both cards are removed. */
        void pairFound(int first, int second);

        /** The last pair is found. */
        void roundWon();
    }

    private static final int NONE = -1;

    private final int[] pairs;
    private final boolean open;
    private final View view;
    private final boolean[] faceUp;
    private final boolean[] removed;
    private final boolean[] gazeOn;
    /** Gauge restarted after a mismatch (v1: its end turns the card as a first card, whatever the state). */
    private final boolean[] restarted;
    private int faceUpCount;
    /** v1 {@code cardAlreadyTurned}: pair of the first card of the current try. */
    private int firstPair = NONE;
    private int remainingPairs;
    private int matches;
    private int mismatches;

    /**
     * @param pairs pair number of each card
     * @param open  {@code true}: open variant (pictures always visible)
     */
    public MemoryRound(int[] pairs, boolean open, View view) {
        this.pairs = pairs.clone();
        this.open = open;
        this.view = view;
        this.faceUp = new boolean[pairs.length];
        this.removed = new boolean[pairs.length];
        this.gazeOn = new boolean[pairs.length];
        this.restarted = new boolean[pairs.length];
        this.remainingPairs = pairs.length / 2;
    }

    /** The gaze entered {@code card}. */
    public void entered(int card) {
        if (removed[card] || faceUp[card] || faceUpCount == 2) {
            return;
        }
        gazeOn[card] = true;
        restarted[card] = false;
        view.startGauge(card);
    }

    /** The gaze left {@code card}. */
    public void exited(int card) {
        if (removed[card]) {
            return;
        }
        if (faceUp[card]) {
            gazeOn[card] = false;
            return;
        }
        if (faceUpCount == 2) {
            return;
        }
        gazeOn[card] = false;
        restarted[card] = false;
        view.stopGauge(card);
    }

    /** The gauge of {@code card} is full. */
    public void fixationCompleted(int card) {
        if (removed[card]) {
            return;
        }
        if (faceUpCount == 2) {
            // A gauge of the other channel (a carer's mouse while the child uses the eye tracker) ending while
            // a pair is shown: v1 never had a third card up; it is ignored.
            gazeOn[card] = false;
            view.stopGauge(card);
            return;
        }
        faceUpCount++;
        faceUp[card] = true;
        if (firstPair == NONE || restarted[card]) {
            restarted[card] = false;
            firstPair = pairs[card];
            view.firstCardChosen(card);
            return;
        }
        view.secondCardChosen(card);
        if (open) {
            compare(card);
        } else {
            view.showPair(card);
        }
    }

    /** Hidden variant: the pair whose second card is {@code secondCard} has been shown long enough. */
    public void pairShown(int secondCard) {
        compare(secondCard);
    }

    private void compare(int secondCard) {
        if (pairs[secondCard] == firstPair) {
            match(secondCard);
        } else {
            mismatch(secondCard);
        }
    }

    private void match(int secondCard) {
        matches++;
        int first = NONE;
        // v1 onCorrectCardSelected: only the two cards of the pair leave the table.
        for (int i = 0; i < pairs.length; i++) {
            if (faceUp[i] && !removed[i] && pairs[i] == pairs[secondCard]) {
                removed[i] = true;
                if (i != secondCard) {
                    first = i;
                }
            }
        }
        firstPair = NONE;
        faceUpCount = 0;
        remainingPairs--;
        view.pairFound(first, secondCard);
        if (remainingPairs == 0) {
            view.roundWon();
        }
    }

    private void mismatch(int secondCard) {
        mismatches++;
        for (int i = 0; i < pairs.length; i++) {
            if (faceUp[i] && !removed[i]) {
                faceUp[i] = false;
                view.cardReleased(i);
            }
        }
        firstPair = NONE;
        faceUpCount = 0;
        if (gazeOn[secondCard]) {
            restarted[secondCard] = true;
            view.startGauge(secondCard);
        }
    }

    /** Whether {@code card} is face up (chosen and not yet released). */
    public boolean faceUp(int card) {
        return faceUp[card] && !removed[card];
    }

    /** Whether {@code card} has been removed (its pair was found). */
    public boolean removed(int card) {
        return removed[card];
    }

    /** Pairs still on the table. */
    public int remainingPairs() {
        return remainingPairs;
    }

    /** v1 {@code totalNbOfTries()}: pairs found plus mismatches. */
    public int tries() {
        return matches + mismatches;
    }
}
