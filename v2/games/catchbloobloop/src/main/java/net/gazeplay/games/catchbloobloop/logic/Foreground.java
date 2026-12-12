package net.gazeplay.games.catchbloobloop.logic;

import java.util.ArrayList;
import java.util.List;

/**
 * The foreground of the backdrops: cut-out elements standing on the bottom of the game area, drawn above
 * BlooBloop (he can hide behind them), placed in proportion to the area. The pictures are trimmed to their opaque
 * box, so the box of an element is its opaque box.
 */
public final class Foreground {

    /**
     * One element.
     *
     * @param path        picture of the game ({@code images/...}), trimmed to its opaque box
     * @param heightRatio height as a fraction of the height of the area
     * @param centreX     horizontal centre as a fraction of the width of the area (near 0 or 1: cut by the edge)
     * @param aspect      width / height of the picture
     */
    public record Element(String path, double heightRatio, double centreX, double aspect) {
    }

    /** Day: a bush cut by the left edge, a lollipop at a third, mushrooms cut by the right edge. */
    public static final List<Element> DAY = List.of(
        new Element("images/day-bush.png", 0.28, 0.04, 393.0 / 364),
        new Element("images/day-lollipop.png", 0.42, 0.215, 376.0 / 546),
        new Element("images/day-mushrooms.png", 0.30, 0.95, 388.0 / 390));
    /** Night: glowing mushrooms on the left, a rock at two thirds, a bush cut by the right edge. */
    public static final List<Element> NIGHT = List.of(
        new Element("images/night-mushrooms.png", 0.28, 0.06, 335.0 / 364),
        new Element("images/night-rock.png", 0.20, 0.79, 353.0 / 260),
        new Element("images/night-bush.png", 0.27, 0.955, 413.0 / 351));

    private Foreground() {
    }

    /** The box of each element in a {@code width} x {@code height} area (possibly partly beyond its edges). */
    public static List<Hideouts.Box> layout(List<Element> elements, double width, double height) {
        List<Hideouts.Box> boxes = new ArrayList<>();
        for (Element element : elements) {
            double h = element.heightRatio() * height;
            double w = h * element.aspect();
            boxes.add(new Hideouts.Box(element.centreX() * width - w / 2, height - h, w, h));
        }
        return boxes;
    }
}
