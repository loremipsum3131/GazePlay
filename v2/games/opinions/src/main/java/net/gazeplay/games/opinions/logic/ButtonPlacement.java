package net.gazeplay.games.opinions.logic;

import net.gazeplay.games.opinions.OpinionsVariant;

import java.util.List;

/**
 * Where v1 {@code OpinionsGame.launch} puts the answer buttons: the top-left corner of each button, from the size
 * of the game area, in the v1 order of {@code middleLayer.getChildren().addAll(...)}.
 *
 * @param picture picture of the button, relative to the game's resources
 * @param x       left of the button
 * @param y       top of the button
 */
public record ButtonPlacement(String picture, double x, double y) {

    /** v1 {@code button.getButton().setRadius(70)}: the light grey disc behind the picture. */
    public static final double RADIUS = 70;

    public static final String THUMB_UP = "images/thumbup.png";
    public static final String THUMB_DOWN = "images/thumbdown.png";
    public static final String NO_OPINION = "images/nocare.png";
    public static final String YES = "images/correct2.png";
    public static final String NO = "images/error.png";

    /** v1: the picture is stretched over a tenth of the width... */
    public static double pictureWidth(double width) {
        return width / 10;
    }

    /** ...and a fifth of the height. */
    public static double pictureHeight(double height) {
        return height / 5;
    }

    /** The buttons of {@code variant} in a game area of {@code width} x {@code height}. */
    public static List<ButtonPlacement> of(OpinionsVariant variant, double width, double height) {
        double left = 0;
        double right = width * 18 / 20;
        double centre = width / 2 - width / 20;
        double top = 0;
        double middle = height * 2 / 5;
        double bottom = height * 16 / 20;
        return switch (variant) {
            case OPINIONS -> List.of(
                new ButtonPlacement(THUMB_UP, left, middle),
                new ButtonPlacement(THUMB_DOWN, right, middle),
                new ButtonPlacement(NO_OPINION, centre, top));
            case ONHB -> List.of(new ButtonPlacement(YES, centre, top), new ButtonPlacement(NO, centre, bottom));
            case ONBH -> List.of(new ButtonPlacement(YES, centre, bottom), new ButtonPlacement(NO, centre, top));
            case ONGD -> List.of(new ButtonPlacement(YES, left, middle), new ButtonPlacement(NO, right, middle));
            case ONDG -> List.of(new ButtonPlacement(YES, right, middle), new ButtonPlacement(NO, left, middle));
        };
    }
}
