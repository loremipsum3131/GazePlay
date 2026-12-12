package net.gazeplay.sdk.mascot;

/** What BlooBloop is for in a game ({@link MascotView#forGame(net.gazeplay.sdk.GameContext, double, MascotRole)}). */
public enum MascotRole {
    /**
     * Accompanies the game (encourages, reacts): left out when the profile turned the mascot off
     * ({@code MASCOT_ENABLED=false}), and then never a gaze target.
     */
    COMPANION,
    /**
     * Is the gameplay itself: the player must look at BlooBloop. Shown whatever {@code MASCOT_ENABLED} says (the
     * other preferences of the profile still apply), so that the game stays playable.
     */
    GAME_TARGET
}
