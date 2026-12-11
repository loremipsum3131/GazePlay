package net.gazeplay.sdk;

import javafx.beans.property.ReadOnlyDoubleProperty;

/** Handle of a fixation registration, with its progress for gauges. */
public interface DwellRegistration extends GazeRegistration {

    /** Progress of the current fixation, from 0 to 1, updated every frame. */
    ReadOnlyDoubleProperty progressProperty();
}
