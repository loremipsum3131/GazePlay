package net.gazeplay.games.soundsoflife;

import net.gazeplay.games.soundsoflife.logic.Scenes;

/** The scene (v1 {@code SoundsOfLifeGameVariant}, same order). Labels: {@code variant.<NAME>}. */
public enum SoundsOfLifeVariant {
    FARM(Scenes.Name.FARM),
    JUNGLE(Scenes.Name.JUNGLE),
    SAVANNA(Scenes.Name.SAVANNA),
    SEA(Scenes.Name.SEA);

    private final Scenes.Name scene;

    SoundsOfLifeVariant(Scenes.Name scene) {
        this.scene = scene;
    }

    /** The scene shown. */
    public Scenes.Scene scene() {
        return Scenes.of(scene);
    }
}
