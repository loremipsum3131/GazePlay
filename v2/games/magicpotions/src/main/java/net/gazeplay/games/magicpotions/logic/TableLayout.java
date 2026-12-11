package net.gazeplay.games.magicpotions.logic;

/**
 * Positions of the v1 {@code MagicPotions.launch}, for a game area of {@code width} x {@code height} and the
 * natural sizes of the pictures (v1 placed the customer, the cauldron and the explosion at their natural size).
 */
public record TableLayout(double width, double height) {

    /** v1: the potions are 10 px above the bottom. */
    public static final double POTION_MARGIN = 10;
    /** v1: top of the customer. */
    public static final double CUSTOMER_Y = 50;
    /** v1: a potion is poured 50 px right of the centre of the cauldron. */
    public static final double POUR_OFFSET = 50;

    /** Width of the box in which a potion picture is fitted (proportions kept). */
    public double potionWidth() {
        return width / 9;
    }

    /** Height of the box in which a potion picture is fitted (proportions kept). */
    public double potionHeight() {
        return height / 4;
    }

    /** Left of the box of {@code potion}: red, yellow, blue from left to right. */
    public double potionX(Primary potion) {
        double blue = width * 6 / 7;
        return switch (potion) {
            case RED -> blue - (potionWidth() + potionWidth()) * 1.5;
            case YELLOW -> blue - potionWidth() * 1.5;
            case BLUE -> blue;
        };
    }

    /** Top of the potion boxes. */
    public double potionY() {
        return height - potionHeight() - POTION_MARGIN;
    }

    /** Left of the customer picture, centred on 2/3 of the width. */
    public double customerX(double pictureWidth) {
        return width * 2 / 3 - pictureWidth / 2;
    }

    /** Centre (x) of the disc of the requested colour, seen through the customer picture. */
    public double requestCentreX() {
        return width * 0.735;
    }

    /** Centre (y) of the disc of the requested colour. */
    public double requestCentreY(double customerHeight) {
        return customerHeight * 0.42;
    }

    /** Radius of the disc of the requested colour. */
    public double requestRadius(double customerHeight) {
        return customerHeight * 0.23;
    }

    /** Left of the cauldron picture. */
    public double cauldronX() {
        return width * 2 / 7;
    }

    /** Top of the cauldron picture, standing on the bottom. */
    public double cauldronY(double cauldronHeight) {
        return height - cauldronHeight;
    }

    /** Centre (x) of the ellipse showing the cauldron's content. */
    public double brewCentreX(double cauldronWidth) {
        return cauldronX() + cauldronWidth / 2;
    }

    /** Centre (y) of the ellipse showing the cauldron's content. */
    public double brewCentreY(double cauldronHeight) {
        return height - cauldronHeight / 1.5;
    }

    /** Horizontal radius of the content (v1: half the picture height). */
    public double brewRadiusX(double cauldronHeight) {
        return cauldronHeight / 2;
    }

    /** Vertical radius of the content (v1: a quarter of the picture width). */
    public double brewRadiusY(double cauldronWidth) {
        return cauldronWidth / 4;
    }

    /** Horizontal translation of a potion over the cauldron while it is poured. */
    public double pourX(double cauldronWidth) {
        return brewCentreX(cauldronWidth) + POUR_OFFSET;
    }

    /** Left of the explosion picture, centred. */
    public double explosionX(double pictureWidth) {
        return (width - pictureWidth) / 2;
    }

    /** Top of the explosion picture, standing on the bottom. */
    public double explosionY(double pictureHeight) {
        return height - pictureHeight;
    }
}
