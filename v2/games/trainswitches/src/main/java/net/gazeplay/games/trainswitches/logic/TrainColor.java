package net.gazeplay.games.trainswitches.logic;

/** Colours of the trains and stations (v1 {@code TrainColors}), with the prefix of their pictures. */
public enum TrainColor {
    BLACK("black"),
    BROWN("brown"),
    DARKBLUE("darkBlue"),
    DARKGREEN("darkGreen"),
    GREEN("green"),
    GREY("grey"),
    LIGHTBLUE("lightBlue"),
    ORANGE("orange"),
    PINK("pink"),
    PURPLE("purple"),
    RED("red"),
    WHITE("white"),
    YELLOW("yellow");

    private final String prefix;

    TrainColor(String prefix) {
        this.prefix = prefix;
    }

    /** Picture of the station, for example {@code images/blackStation.png}. */
    public String station() {
        return "images/" + prefix + "Station.png";
    }

    /** First picture of the locomotive. */
    public String loco() {
        return "images/" + prefix + "Loco.png";
    }

    /** Second picture of the locomotive. */
    public String loco2() {
        return "images/" + prefix + "Loco2.png";
    }
}
