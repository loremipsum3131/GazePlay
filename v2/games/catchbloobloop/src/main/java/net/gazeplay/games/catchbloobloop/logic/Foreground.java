package net.gazeplay.games.catchbloobloop.logic;

import java.util.ArrayList;
import java.util.List;

/**
 * The foreground of the backdrops: elements standing on the bottom of the game area, drawn above BlooBloop (he can
 * hide behind them), placed in proportion to the area. Each drawing is fitted to its box, so the box of an element is
 * its opaque box.
 */
public final class Foreground {

    /**
     * One element.
     *
     * @param id          name of the drawing ({@code day-bush}...), fitted to its opaque box
     * @param heightRatio height as a fraction of the height of the area
     * @param centreX     horizontal centre as a fraction of the width of the area (near 0 or 1: cut by the edge)
     * @param aspect      width / height of the picture
     * @param halo        reach of its glow beyond its opaque box (left, right and top), as a fraction of its height
     */
    public record Element(String id, double heightRatio, double centreX, double aspect, double halo) {

        /** An element without glow. */
        public Element(String id, double heightRatio, double centreX, double aspect) {
            this(id, heightRatio, centreX, aspect, 0);
        }
    }

    /** Day: a bush cut by the left edge, a lollipop at a third, mushrooms cut by the right edge. */
    public static final List<Element> DAY = List.of(
        new Element("day-bush", 0.28, 0.04, 1.134),
        new Element("day-lollipop", 0.42, 0.215, 376.0 / 546),
        new Element("day-mushrooms", 0.30, 0.95, 1.144));
    /** Night: glowing mushrooms on the left, a rock at two thirds, a bush cut by the right edge. */
    public static final List<Element> NIGHT = List.of(
        new Element("night-mushrooms", 0.28, 0.06, 0.997, 0.09),
        new Element("night-rock", 0.20, 0.79, 1.449),
        new Element("night-bush", 0.27, 0.955, 413.0 / 351));

    private Foreground() {
    }

    /**
     * The space each element covers in a {@code width} x {@code height} area: its opaque box widened by the reach of
     * its glow (left, right and top). BlooBloop's gaze target never lies there, his normal places keep clear of it.
     */
    public static List<Hideouts.Box> covers(List<Element> elements, double width, double height) {
        List<Hideouts.Box> boxes = layout(elements, width, height);
        List<Hideouts.Box> covers = new ArrayList<>();
        for (int i = 0; i < boxes.size(); i++) {
            Hideouts.Box box = boxes.get(i);
            double halo = elements.get(i).halo() * box.height();
            covers.add(new Hideouts.Box(box.x() - halo, box.y() - halo, box.width() + 2 * halo, box.height() + halo));
        }
        return covers;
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
