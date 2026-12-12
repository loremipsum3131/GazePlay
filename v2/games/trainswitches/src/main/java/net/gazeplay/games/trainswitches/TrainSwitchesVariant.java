package net.gazeplay.games.trainswitches;

import net.gazeplay.games.trainswitches.logic.Mode;
import net.gazeplay.sdk.GroupedVariant;
import net.gazeplay.sdk.NumberedVariant;
import net.gazeplay.sdk.VariantNumber;

/**
 * v1 {@code TrainSwitchesGameVariantGenerator}: 3, 8 or 13 stations (the v1 tabs) and how the trains are sent, in v1
 * order. Every variant takes the number of trains (v1 text field of the variant dialog, 10 by default), which all
 * modes use: the game ends when that many trains have reached a station.
 */
public enum TrainSwitchesVariant implements GroupedVariant, NumberedVariant {
    STATIONS_3_CLASSIC(3, Mode.CLASSIC),
    STATIONS_3_PAUSE(3, Mode.PAUSE),
    STATIONS_3_INFINITE(3, Mode.INFINITE),
    STATIONS_3_UNIQUE(3, Mode.UNIQUE),
    STATIONS_8_CLASSIC(8, Mode.CLASSIC),
    STATIONS_8_PAUSE(8, Mode.PAUSE),
    STATIONS_8_INFINITE(8, Mode.INFINITE),
    STATIONS_8_UNIQUE(8, Mode.UNIQUE),
    STATIONS_13_CLASSIC(13, Mode.CLASSIC),
    STATIONS_13_PAUSE(13, Mode.PAUSE),
    STATIONS_13_INFINITE(13, Mode.INFINITE),
    STATIONS_13_UNIQUE(13, Mode.UNIQUE);

    /**
     * v1: a text field holding 10; any whole number was accepted, but 0 or less never ends the game (no train
     * leaves). Bounded here to 1..100.
     */
    static final VariantNumber TRAINS = new VariantNumber("trains", 1, 100, 10);

    private final int stations;
    private final Mode mode;

    TrainSwitchesVariant(int stations, Mode mode) {
        this.stations = stations;
        this.mode = mode;
    }

    int stations() {
        return stations;
    }

    Mode mode() {
        return mode;
    }

    @Override
    public String group() {
        return "STATIONS_" + stations;
    }

    @Override
    public VariantNumber number() {
        return TRAINS;
    }
}
