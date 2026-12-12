package net.gazeplay.games.trainswitches.logic;

import java.util.ArrayList;
import java.util.List;

/**
 * A railway network of v1 ({@code initLevel3}, {@code initLevel8}, {@code initLevel13}), in grid coordinates: the
 * game area, minus a 100 px margin on the left and at the top, is divided into {@code width} x {@code height} cells and
 * grid point (x, y) is drawn at {@code margin + x * cell}.
 *
 * @param stations     number of stations, the level number of v1 (3, 8, 13)
 * @param width        v1 {@code levelWidth}
 * @param height       v1 {@code levelHeight}
 * @param cave         where the trains come out (v1 cave position)
 * @param trainHeading direction of the trains when they come out of the cave
 * @param sections     every section, in v1 creation (and drawing) order; the first one leaves the cave
 * @param switches     every switch, in v1 creation order
 * @param stationList  every station, in v1 creation order (also the order of the colours a train is drawn from)
 */
public record Level(int stations, int width, int height, Point cave, Direction trainHeading,
                    List<Section> sections, List<Switch> switches, List<Station> stationList) {

    public Level {
        sections = List.copyOf(sections);
        switches = List.copyOf(switches);
        stationList = List.copyOf(stationList);
    }

    /** A grid point. */
    public record Point(double x, double y) {
    }

    /**
     * A section of track: a polyline from its first point, travelled in {@code seconds} at normal speed.
     *
     * @param points  first point (v1 {@code MoveTo}) then the corners and the end (v1 {@code LineTo})
     * @param seconds v1 {@code Section.size}: duration of the travel at rate 1
     */
    public record Section(List<Point> points, double seconds) {

        public Section {
            points = List.copyOf(points);
        }

        /** Last point. */
        public Point end() {
            return points.get(points.size() - 1);
        }
    }

    /** One of the two positions of a switch: the curve drawn on it, from the input side to the output side. */
    public record Curve(Direction input, Direction output) {
    }

    /**
     * A switch at {@code at}: position {@code i} draws {@code curves.get(i)} and sends the trains on section
     * {@code outputs.get(i)} (an index in {@link Level#sections()}). Position 0 is selected at the start.
     */
    public record Switch(Point at, List<Curve> curves, List<Integer> outputs) {

        public Switch {
            curves = List.copyOf(curves);
            outputs = List.copyOf(outputs);
        }
    }

    /** A station of {@code color} at {@code at}. */
    public record Station(TrainColor color, Point at) {
    }

    /** The colours of the stations: a train takes one of them at random (v1 {@code colors}). */
    public List<TrainColor> colors() {
        return stationList.stream().map(Station::color).toList();
    }

    /** The level of v1 for {@code stations} (3, 8 or 13; v1 used level 3 for any other number). */
    public static Level of(int stations) {
        return switch (stations) {
            case 8 -> level8();
            case 13 -> level13();
            default -> level3();
        };
    }

    private static Level level3() {
        Builder b = new Builder(3, 5, 3, 0, 0, Direction.RIGHT);
        b.section(0, 0, 5).to(4, 0).to(4, 1);
        Builder.SwitchBuilder s1 = b.switchAt(4, 1);
        s1.curve(Direction.UP, Direction.DOWN).curve(Direction.UP, Direction.LEFT);
        s1.output(0, 2).to(4, 2).to(3, 2);
        s1.output(1, 4).to(2, 1).to(2, 2).to(1, 2);
        Builder.SwitchBuilder s2 = b.switchAt(1, 2);
        s2.curve(Direction.RIGHT, Direction.UP).curve(Direction.RIGHT, Direction.LEFT);
        s2.output(0, 1).to(1, 1);
        s2.output(1, 2).to(0, 2).to(0, 1);
        b.station(TrainColor.LIGHTBLUE, 0, 1);
        b.station(TrainColor.WHITE, 1, 1);
        b.station(TrainColor.YELLOW, 3, 2);
        return b.build();
    }

    private static Level level8() {
        Builder b = new Builder(8, 7, 5, 6, 4, Direction.LEFT);
        b.section(6, 4, 3).to(3, 4);
        Builder.SwitchBuilder s1 = b.switchAt(3, 4);
        s1.curve(Direction.RIGHT, Direction.UP).output(0, 2).to(3, 3).to(4, 3);
        s1.curve(Direction.RIGHT, Direction.LEFT).output(1, 2).to(2, 4).to(2, 3);
        Builder.SwitchBuilder s2 = b.switchAt(2, 3);
        s2.curve(Direction.DOWN, Direction.UP).output(0, 2).to(2, 1);
        s2.curve(Direction.DOWN, Direction.LEFT).output(1, 3).to(0, 3).to(0, 2);
        Builder.SwitchBuilder s3 = b.switchAt(0, 2);
        s3.curve(Direction.DOWN, Direction.UP).output(0, 1).to(0, 1);
        s3.curve(Direction.DOWN, Direction.RIGHT).output(1, 1).to(1, 2);
        Builder.SwitchBuilder s4 = b.switchAt(2, 1);
        s4.curve(Direction.DOWN, Direction.UP).output(0, 1).to(2, 0);
        s4.curve(Direction.DOWN, Direction.LEFT).output(1, 1).to(1, 1);
        Builder.SwitchBuilder s5 = b.switchAt(4, 3);
        s5.curve(Direction.LEFT, Direction.UP).output(0, 2).to(4, 1);
        s5.curve(Direction.LEFT, Direction.RIGHT).output(1, 3).to(6, 3).to(6, 2);
        Builder.SwitchBuilder s6 = b.switchAt(4, 1);
        s6.curve(Direction.DOWN, Direction.UP).output(0, 1).to(4, 0);
        s6.curve(Direction.DOWN, Direction.LEFT).output(1, 1).to(3, 1);
        Builder.SwitchBuilder s7 = b.switchAt(6, 2);
        s7.curve(Direction.DOWN, Direction.UP).output(0, 1).to(6, 1);
        s7.curve(Direction.DOWN, Direction.LEFT).output(1, 1).to(5, 2);
        b.station(TrainColor.LIGHTBLUE, 0, 1);
        b.station(TrainColor.WHITE, 1, 2);
        b.station(TrainColor.YELLOW, 1, 1);
        b.station(TrainColor.GREEN, 2, 0);
        b.station(TrainColor.PURPLE, 3, 1);
        b.station(TrainColor.PINK, 5, 2);
        b.station(TrainColor.BLACK, 6, 1);
        b.station(TrainColor.RED, 4, 0);
        return b.build();
    }

    private static Level level13() {
        Builder b = new Builder(13, 7, 5, 0, 2, Direction.RIGHT);
        b.section(0, 2, 3).to(3, 2);
        twoWay(b, 3, 2, Direction.LEFT, Direction.RIGHT, 4, 2, Direction.DOWN, 3, 3);
        twoWay(b, 3, 3, Direction.UP, Direction.DOWN, 3, 4, Direction.LEFT, 2, 3);
        twoWay(b, 4, 2, Direction.LEFT, Direction.RIGHT, 5, 2, Direction.DOWN, 4, 3);
        twoWay(b, 2, 3, Direction.RIGHT, Direction.LEFT, 1, 3, Direction.DOWN, 2, 4);
        twoWay(b, 1, 3, Direction.RIGHT, Direction.LEFT, 0, 3, Direction.DOWN, 1, 4);
        twoWay(b, 4, 3, Direction.UP, Direction.RIGHT, 5, 3, Direction.DOWN, 4, 4);
        twoWay(b, 5, 2, Direction.LEFT, Direction.RIGHT, 6, 2, Direction.UP, 5, 1);
        twoWay(b, 5, 3, Direction.LEFT, Direction.RIGHT, 6, 3, Direction.DOWN, 5, 4);
        twoWay(b, 5, 1, Direction.DOWN, Direction.LEFT, 4, 1, Direction.UP, 5, 0);
        twoWay(b, 4, 1, Direction.RIGHT, Direction.LEFT, 3, 1, Direction.UP, 4, 0);
        twoWay(b, 3, 1, Direction.RIGHT, Direction.LEFT, 2, 1, Direction.UP, 3, 0);
        Builder.SwitchBuilder s12 = b.switchAt(2, 1);
        s12.curve(Direction.RIGHT, Direction.LEFT).output(0, 2).to(1, 1).to(1, 0);
        s12.curve(Direction.RIGHT, Direction.UP).output(1, 1).to(2, 0);
        b.station(TrainColor.BLACK, 1, 0);
        b.station(TrainColor.BROWN, 2, 0);
        b.station(TrainColor.DARKBLUE, 3, 0);
        b.station(TrainColor.DARKGREEN, 4, 0);
        b.station(TrainColor.GREEN, 5, 0);
        b.station(TrainColor.GREY, 1, 4);
        b.station(TrainColor.LIGHTBLUE, 2, 4);
        b.station(TrainColor.ORANGE, 3, 4);
        b.station(TrainColor.PINK, 4, 4);
        b.station(TrainColor.PURPLE, 5, 4);
        b.station(TrainColor.RED, 0, 3);
        b.station(TrainColor.WHITE, 6, 2);
        b.station(TrainColor.YELLOW, 6, 3);
        return b.build();
    }

    /** A switch of level 13 whose two outputs are one cell long, each to a neighbouring point. */
    private static void twoWay(Builder b, int x, int y, Direction input, Direction first, int firstX, int firstY,
                               Direction second, int secondX, int secondY) {
        Builder.SwitchBuilder s = b.switchAt(x, y);
        s.curve(input, first).output(0, 1).to(firstX, firstY);
        s.curve(input, second).output(1, 1).to(secondX, secondY);
    }

    /** Builds a level with the calls of v1, in the same order (sections are drawn in creation order). */
    private static final class Builder {

        /** v1 default {@code Section.size} of a switch output (always changed by the levels). */
        private static final double DEFAULT_SECONDS = 2;

        private final int stations;
        private final int width;
        private final int height;
        private final Point cave;
        private final Direction heading;
        private final List<SectionBuilder> sections = new ArrayList<>();
        private final List<SwitchBuilder> switches = new ArrayList<>();
        private final List<Station> stationList = new ArrayList<>();

        Builder(int stations, int width, int height, int caveX, int caveY, Direction heading) {
            this.stations = stations;
            this.width = width;
            this.height = height;
            this.cave = new Point(caveX, caveY);
            this.heading = heading;
        }

        SectionBuilder section(double x, double y, double seconds) {
            SectionBuilder section = new SectionBuilder(new Point(x, y), seconds);
            sections.add(section);
            return section;
        }

        /** v1 {@code createSwitch}: also creates its two output sections, starting at the switch. */
        SwitchBuilder switchAt(double x, double y) {
            SwitchBuilder s = new SwitchBuilder(new Point(x, y));
            s.outputs.add(sections.size());
            section(x, y, DEFAULT_SECONDS);
            s.outputs.add(sections.size());
            section(x, y, DEFAULT_SECONDS);
            switches.add(s);
            return s;
        }

        void station(TrainColor color, double x, double y) {
            stationList.add(new Station(color, new Point(x, y)));
        }

        Level build() {
            return new Level(stations, width, height, cave, heading,
                sections.stream().map(s -> new Section(s.points, s.seconds)).toList(),
                switches.stream().map(s -> new Switch(s.at, s.curves, s.outputs)).toList(),
                stationList);
        }

        static final class SectionBuilder {
            private final List<Point> points = new ArrayList<>();
            private double seconds;

            SectionBuilder(Point start, double seconds) {
                points.add(start);
                this.seconds = seconds;
            }

            SectionBuilder to(double x, double y) {
                points.add(new Point(x, y));
                return this;
            }
        }

        final class SwitchBuilder {
            private final Point at;
            private final List<Curve> curves = new ArrayList<>();
            private final List<Integer> outputs = new ArrayList<>();

            SwitchBuilder(Point at) {
                this.at = at;
            }

            SwitchBuilder curve(Direction input, Direction output) {
                curves.add(new Curve(input, output));
                return this;
            }

            /** Output {@code index}, travelled in {@code seconds} (v1 {@code getOutput(i).setSize}). */
            SectionBuilder output(int index, double seconds) {
                SectionBuilder section = sections.get(outputs.get(index));
                section.seconds = seconds;
                return section;
            }
        }
    }
}
