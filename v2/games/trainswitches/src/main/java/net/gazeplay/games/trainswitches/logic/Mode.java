package net.gazeplay.games.trainswitches.logic;

/** How the trains are sent (v1 variant string). */
public enum Mode {

    /** v1 {@code ClassicTrain}: a train every 3 s until all are sent. */
    CLASSIC,

    /** v1 {@code PauseTrain}: the game pauses when a train reaches a switch, until the player resumes it. */
    PAUSE,

    /** v1 {@code InfiniteTrain}: a train that reaches the wrong station is sent again. */
    INFINITE,

    /** v1 {@code UniqueTrain}: one train at a time, the next one leaves when the previous one arrives. */
    UNIQUE
}
