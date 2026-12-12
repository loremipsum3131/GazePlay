package net.gazeplay.games.catchbloobloop;

/** Size of BlooBloop. Labels: {@code variant.<NAME>}. */
public enum CatchBlooBloopVariant {
    LARGE(0.56),
    MEDIUM(0.38),
    SMALL(0.22);

    private final double ratio;

    CatchBlooBloopVariant(double ratio) {
        this.ratio = ratio;
    }

    /**
     * Side of BlooBloop's box as a fraction of the short side of the game area, before the size preference of the
     * profile (about 600, 410 and 240 pixels on a 1920 x 1080 screen).
     */
    public double ratio() {
        return ratio;
    }
}
