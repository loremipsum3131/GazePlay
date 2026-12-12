package net.gazeplay.games.colors.logic;

import java.util.List;
import java.util.Optional;

/**
 * The pictures to colour and the v1 "previous" and "next" buttons ({@code ColorsGame.changeImageNext/Prev}), with
 * the v1 quirk: when the game started on the caregiver's picture, the first "previous" or "next" shows the default
 * picture (the flower), whatever the index; the list is then followed from that index.
 * <p>
 * Also decides which picture the game starts on: v1 kept the path of the last picture loaded by the caregiver
 * ({@code COLORS_DEFAULT_IMAGE}) and forgot it as soon as "previous" or "next" was used.
 */
public final class Gallery {

    /** v1 {@code imageToColor}, in v1 order (the v1 JPEG pictures are PNG files here). */
    public static final List<String> PICTURES = List.of(
        "draw-flower.png",
        "draw-cupcake.png",
        "draw-dolphin.png",
        "draw-apple.png",
        "draw-home.png",
        "draw-leaf.png",
        "draw-sun.png",
        "draw-turtle.png",
        "draw-nature.png",
        "draw-butterfly.png",
        "draw-cake.png",
        "draw-rabbit.png",
        "draw-aqua.png",
        "draw-grape.png",
        "draw-manuel.png",
        "draw-sunmoon.png",
        "draw-hellokitty.png");

    /** v1 {@code DEFAULT_VALUE_COLORS_DEFAULT_IMAGE}: the flower. */
    public static final String DEFAULT_PICTURE = PICTURES.get(0);

    /** Saved state when the game must start on the caregiver's picture. */
    public static final String STATE_CAREGIVER = "caregiver";

    /** Saved state once "previous" or "next" was used: the game starts on the default picture. */
    public static final String STATE_DEFAULT = "default";

    /** Where the first picture comes from. */
    public enum StartPicture {
        /** The picture the caregiver loaded with v2, kept by the game. */
        SAVED,
        /** The picture the caregiver loaded with v1 ({@code COLORS_DEFAULT_IMAGE}), when v2 has never saved one. */
        V1_SETTING,
        /** The default picture. */
        DEFAULT
    }

    private int index;
    /** v1 {@code defaultImg}: true until the default picture has been shown once. */
    private boolean defaultPending = true;

    /** Where the first picture comes from, given the state the game saved last ({@link #STATE_CAREGIVER}...). */
    public static StartPicture startPicture(Optional<String> savedState) {
        if (savedState.isEmpty()) {
            return StartPicture.V1_SETTING;
        }
        String state = savedState.get().strip();
        if (STATE_CAREGIVER.equals(state)) {
            return StartPicture.SAVED;
        }
        if (STATE_DEFAULT.equals(state)) {
            return StartPicture.DEFAULT;
        }
        return StartPicture.V1_SETTING;
    }

    /** The game starts on the default picture (no picture of the caregiver): the default has been shown. */
    public String startOnDefault() {
        defaultPending = false;
        return DEFAULT_PICTURE;
    }

    /** v1 {@code changeImageNext}. */
    public String next() {
        index++;
        if (index > PICTURES.size() - 1) {
            index = 0;
        }
        return current();
    }

    /** v1 {@code changeImagePrev}. */
    public String previous() {
        index--;
        if (index < 0) {
            index = PICTURES.size() - 1;
        }
        return current();
    }

    /** Index of the picture in {@link #PICTURES} (v1 {@code index}). */
    public int index() {
        return index;
    }

    private String current() {
        if (defaultPending) {
            defaultPending = false;
            return DEFAULT_PICTURE;
        }
        return PICTURES.get(index);
    }
}
