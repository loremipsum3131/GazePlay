package net.gazeplay.games.pianosight;

import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.SequentialTransition;
import javafx.animation.Timeline;
import javafx.scene.Group;
import javafx.scene.control.Button;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.image.ImageView;
import javafx.scene.paint.Color;
import javafx.scene.paint.Paint;
import javafx.scene.shape.Arc;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Shape;
import javafx.scene.shape.StrokeLineJoin;
import javafx.scene.shape.StrokeType;
import javafx.util.Duration;
import net.gazeplay.games.pianosight.logic.PianoRules;
import net.gazeplay.games.pianosight.logic.Song;
import net.gazeplay.gaze.GazeEventType;
import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;

import javax.sound.midi.InvalidMidiDataException;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.util.List;
import java.util.OptionalInt;

/**
 * Piano (v1 {@code Piano}): a ring of white and black tiles around a circle. A fixation on a tile plays a note of the
 * Java synthesizer, freely or by following the lit tiles of a song (v1 {@code RIVER.mid}, or a MIDI file the
 * caregiver opens with the "Open" button). Rules in {@link PianoRules}; this class draws them, with the v1 gauges
 * (fixation without delay) and fragments bursting from the point where the gaze entered the tile.
 */
@GazePlayGame(id = "pianosight", legacyName = "Piano",
    category = {GameCategory.ACTION_REACTION, GameCategory.SELECTION, GameCategory.MULTIMEDIA},
    variants = PianoVariant.class)
public final class PianoGame implements Game<PianoVariant> {

    static final String TILE_STYLE = "piano-tile";
    static final String CIRCLE_STYLE = "piano-circle";
    static final String OPEN_STYLE = "piano-open";
    static final String GAUGE_STYLE = "piano-gauge";
    static final String FRAGMENT_STYLE = "piano-fragment";
    /** v1 default {@code TILE_COLORS}: the tile to play. */
    static final Color TILE_COLOR = Color.web("FFA500");
    /** v1 default song. */
    static final String DEFAULT_SONG = "songs/RIVER.mid";

    private static final System.Logger LOG = System.getLogger(PianoGame.class.getName());
    private static final int FRAGMENTS = 5;
    private static final Color WHITE_PRESSED = Color.GAINSBORO.darker();
    private static final Color BLACK_PRESSED = Color.DIMGREY.darker();
    /** v1 index and "size" of the circle's gauge ({@code createProgressIndicator(12, 2.3, ...)}). */
    private static final int CIRCLE_GAUGE_INDEX = 12;
    private static final double CIRCLE_GAUGE_SIZE = 2.3;

    private GameContext context;
    private PianoRules rules;
    private double width;
    private double height;
    private double centerX;
    private double centerY;
    private final Shape[] tiles = new Shape[PianoRules.TILES];
    private final double[] tileSizes = new double[PianoRules.TILES];
    private final double[] entryX = new double[PianoRules.TILES];
    private final double[] entryY = new double[PianoRules.TILES];
    private final ImageView[] fragments = new ImageView[FRAGMENTS];
    private Circle circle;
    /**
     * The gauges and fixations of the tiles, then of the circle (v1 created one of each at every entry: the eye
     * tracker can be on a black tile and on the white tile under it at once, and both play).
     */
    private final ProgressIndicator[] gauges = new ProgressIndicator[PianoRules.TILES + 1];
    private final Timeline[] timelines = new Timeline[PianoRules.TILES + 1];
    /** v1 {@code timelineProgressBar}: the fixation started last, stopped when the gaze leaves any tile. */
    private Timeline current;
    /** v1 {@code progressIndicator}: the gauge shown last, hidden by a burst and when the gaze leaves any tile. */
    private ProgressIndicator currentGauge;
    private Timeline burstIn;
    private Timeline burstOut;
    private SequentialTransition burst;

    @Override
    public void start(GameContext gameContext, PianoVariant variant) {
        this.context = gameContext;
        this.rules = new PianoRules(variant == PianoVariant.NORMAL);
        width = context.widthProperty().get();
        height = context.heightProperty().get();
        centerX = width / 2;
        centerY = height / 2.2;

        // v1 order: the fragments (behind the keyboard), the tiles, the circle, the Open button; gauges on top.
        Group piano = new Group();
        for (int i = 0; i < FRAGMENTS; i++) {
            ImageView fragment = new ImageView(context.assets().image("images/" + i + ".png"));
            fragment.setOpacity(0);
            fragment.setPreserveRatio(true);
            fragment.setFitHeight(height / 10);
            fragment.setX(-100);
            fragment.setY(-100);
            fragment.getStyleClass().add(FRAGMENT_STYLE);
            fragments[i] = fragment;
            piano.getChildren().add(fragment);
        }
        Circle inner = new Circle(centerX, centerY, height / 4);
        for (int i = 0; i < 7; i++) {
            tiles[i] = tile(i, 360d / 7d, 2.3, -90 + 720d / 7d, inner);
        }
        double halfAngle = 360d / 14d;
        for (int i = 7; i < PianoRules.TILES; i++) {
            tiles[i] = tile(i, halfAngle, 2.7, -90 + 720d / 7d + 2 * halfAngle + halfAngle / 2, inner);
        }
        piano.getChildren().addAll(tiles);

        circle = new Circle(centerX, centerY, height / 5);
        circle.setFill(Color.BLACK);
        circle.setStroke(Color.BLACK);
        circle.setStrokeWidth(10);
        circle.setOpacity(0);
        circle.getStyleClass().add(CIRCLE_STYLE);
        piano.getChildren().add(circle);
        piano.getChildren().add(openButton());

        context.root().getChildren().add(piano);
        for (int i = 0; i < gauges.length; i++) {
            ProgressIndicator gauge = new ProgressIndicator(0);
            gauge.setMinSize(width / 20, height / 20);
            gauge.setMouseTransparent(true);
            gauge.setOpacity(0);
            gauge.getStyleClass().add(GAUGE_STYLE);
            gauges[i] = gauge;
            timelines[i] = context.scope().animate(new Timeline());
        }
        context.root().getChildren().addAll(gauges);
        burstIn = new Timeline();
        burstOut = new Timeline();
        burst = context.scope().animate(new SequentialTransition(burstIn, burstOut));

        try (InputStream song = URI.create(context.assets().url(DEFAULT_SONG)).toURL().openStream()) {
            load(Song.read(song));
        } catch (IOException | InvalidMidiDataException e) {
            throw new IllegalStateException("Cannot read " + DEFAULT_SONG, e);
        }

        // v1: GAZE_ENTERED / GAZE_EXITED filters and MOUSE_ENTERED / MOUSE_EXITED filters on each tile.
        for (int i = 0; i < PianoRules.TILES; i++) {
            int tile = i;
            context.gaze().onGaze(tiles[i], (type, x, y) -> {
                if (type == GazeEventType.ENTERED) {
                    entryX[tile] = x;
                    entryY[tile] = y;
                    enterTile(tile);
                } else if (type == GazeEventType.EXITED) {
                    exitTile(tile);
                }
            });
        }
        // v1: entry filters only on the circle: its gauge goes on when the gaze leaves.
        context.gaze().onGaze(circle, (type, x, y) -> {
            if (type == GazeEventType.ENTERED && rules.enterCircle()) {
                startGauge(PianoRules.TILES, CIRCLE_GAUGE_INDEX, CIRCLE_GAUGE_SIZE, false, this::finishCircle);
            }
        });
    }

    /** v1 {@code createArc}: a ring sector of the tile, without the middle of the keyboard. */
    private Shape tile(int index, double angle, double divisor, double origin, Circle inner) {
        double size = height / divisor;
        double theta = index * 360d / 7d - origin;
        Arc arc = new Arc(centerX, centerY, size, size, theta, angle);
        arc.setType(ArcType.ROUND);
        Shape tile = Shape.subtract(arc, inner);
        tile.setStroke(Color.BLACK);
        tile.setStrokeLineJoin(StrokeLineJoin.ROUND);
        tile.setStrokeType(StrokeType.CENTERED);
        tile.setStrokeWidth(10);
        tile.setFill(paint(PianoRules.normal(index)));
        tile.getStyleClass().addAll(TILE_STYLE, TILE_STYLE + "-" + index);
        if (PianoRules.hidden(index)) {
            tile.setOpacity(0);
            tile.setDisable(true);
        }
        tileSizes[index] = size;
        return tile;
    }

    /**
     * v1 "Open" button of the caregiver, by click: opens a MIDI file. It fades to 0.1 after 2 s and shows again
     * while the mouse is over it.
     */
    private Button openButton() {
        ImageView picture = new ImageView(context.assets().image("images/1.png"));
        Button open = new Button(context.translations().text("button.open"), picture);
        open.setOpacity(1);
        open.setPrefWidth(width / 7);
        open.setPrefHeight(height / 7);
        picture.setPreserveRatio(true);
        picture.setFitHeight(open.getPrefHeight());
        open.getStyleClass().add(OPEN_STYLE);
        Timeline fade = context.scope().animate(new Timeline(
            new KeyFrame(Duration.seconds(1), new KeyValue(open.opacityProperty(), 0.1, Interpolator.LINEAR))));
        fade.setDelay(Duration.seconds(2));
        fade.play();
        // v1: opacity set on MOUSE_ENTERED / MOUSE_EXITED of the button (the mouse of the caregiver only).
        context.scope().listen(open.hoverProperty(), (observable, was, hover) -> open.setOpacity(hover ? 1 : 0.1));
        context.caregiver().onClick(open, () -> context.caregiver().chooseFile(
            context.translations().text("dialog.title"), context.translations().text("dialog.filter"),
            List.of("midi", "mid"), this::loadChosen));
        return open;
    }

    private void loadChosen(byte[] midi) {
        Song song;
        try {
            song = Song.read(midi);
        } catch (IOException | InvalidMidiDataException | IllegalArgumentException e) {
            LOG.log(System.Logger.Level.WARNING, "The chosen file is not a readable MIDI file", e);
            return;
        }
        load(song);
    }

    /** v1 {@code loadMusicStream}. */
    private void load(Song song) {
        context.stats().addGoalsToReach(song.noteCount());
        rules.load(song);
        refresh();
    }

    private void enterTile(int tile) {
        if (rules.enterTile(tile)) {
            startGauge(tile, tile, tileSizes[tile], true, () -> finishTile(tile));
        }
        refresh();
    }

    private void exitTile(int tile) {
        if (current != null) {
            current.stop();
            currentGauge.setOpacity(0);
            currentGauge.setProgress(0);
        }
        rules.exitTile(tile);
        refresh();
    }

    private void finishTile(int tile) {
        OptionalInt key = rules.finishTile(tile);
        if (key.isPresent()) {
            play(key.getAsInt());
            context.stats().goalReached();
            explode(entryX[tile], entryY[tile]);
        }
        refresh();
    }

    private void finishCircle() {
        PianoRules.CircleOutcome outcome = rules.finishCircle();
        play(outcome.key());
        context.stats().goalReached();
        if (outcome.completed()) {
            refresh();
            currentGauge.setOpacity(0);
        }
    }

    private void play(int key) {
        if (key >= 0 && key <= 127) {
            context.audio().note(0, key);
        }
    }

    /** v1 gauge: a fixation without delay ({@code Timeline} of {@code FIXATION_LENGTH}), placed near the tile. */
    private void startGauge(int slot, int index, double size, boolean userColour, Runnable then) {
        ProgressIndicator gauge = gauges[slot];
        Timeline timeline = timelines[slot];
        placeGauge(gauge, index, size);
        // v1: the user's colour on the gauges of the tiles, the default one on the circle's.
        gauge.setStyle(userColour ? context.settings().progressBarStyle() : "");
        gauge.setOpacity(1);
        gauge.setProgress(0);
        timeline.stop();
        timeline.getKeyFrames().setAll(new KeyFrame(Duration.millis((double) context.settings().fixationLength().toMillis()),
            new KeyValue(gauge.progressProperty(), 1)));
        timeline.setOnFinished(event -> then.run());
        current = timeline;
        currentGauge = gauge;
        timeline.playFromStart();
    }

    /** v1 {@code createProgressIndicator}: the place of the gauge of each tile. */
    private void placeGauge(ProgressIndicator gauge, int index, double size) {
        double[] offset = switch (index) {
            case 0 -> new double[] {0.70, -0.20};
            case 1 -> new double[] {0.25, -0.75};
            case 2 -> new double[] {-0.50, -0.75};
            case 3 -> new double[] {-0.85, -0.15};
            case 4 -> new double[] {-0.70, 0.40};
            case 5 -> new double[] {-0.10, 0.75};
            case 6 -> new double[] {0.55, 0.40};
            case 7 -> new double[] {0.25, 0.75};
            case 9 -> new double[] {0.55, -0.6};
            case 10 -> new double[] {-0.10, -0.90};
            case 11 -> new double[] {-0.75, -0.6};
            case 13 -> new double[] {-0.50, 0.75};
            default -> new double[] {-0.10, 0};
        };
        gauge.setTranslateX(centerX + size * offset[0]);
        gauge.setTranslateY(centerY + size * offset[1]);
    }

    /** v1 {@code explose}: the fragments appear at ({@code x}, {@code y}) and fly to a random edge in 1 s. */
    private void explode(double x, double y) {
        currentGauge.setOpacity(0);
        burst.stop();
        burstIn.getKeyFrames().clear();
        burstOut.getKeyFrames().clear();
        for (ImageView fragment : fragments) {
            burstIn.getKeyFrames().addAll(
                new KeyFrame(Duration.millis(1), new KeyValue(fragment.xProperty(), x, Interpolator.LINEAR)),
                new KeyFrame(Duration.millis(1), new KeyValue(fragment.yProperty(), y, Interpolator.EASE_OUT)),
                new KeyFrame(Duration.millis(1), new KeyValue(fragment.opacityProperty(), 1)));
            double endX;
            double endY;
            switch (context.random().nextInt(4)) {
                case 0 -> {
                    endX = 0;
                    endY = context.random().nextDouble() * height;
                }
                case 1 -> {
                    endX = context.random().nextDouble() * width;
                    endY = 0;
                }
                case 2 -> {
                    endX = width;
                    endY = context.random().nextDouble() * height;
                }
                default -> {
                    endX = context.random().nextDouble() * width;
                    endY = height;
                }
            }
            burstOut.getKeyFrames().addAll(
                new KeyFrame(Duration.millis(1000), new KeyValue(fragment.xProperty(), endX, Interpolator.LINEAR)),
                new KeyFrame(Duration.millis(1000), new KeyValue(fragment.yProperty(), endY, Interpolator.EASE_OUT)),
                new KeyFrame(Duration.millis(1000), new KeyValue(fragment.opacityProperty(), 0)));
        }
        burst.playFromStart();
    }

    private void refresh() {
        for (int i = 0; i < PianoRules.TILES; i++) {
            tiles[i].setFill(paint(rules.fill(i)));
        }
        circle.setFill(rules.circleLit() ? TILE_COLOR : Color.BLACK);
        circle.setOpacity(rules.circleLit() ? 1 : 0);
    }

    /** Colour of a fill of {@link PianoRules}. */
    private static Paint paint(int fill) {
        if (fill == PianoRules.LIT) {
            return TILE_COLOR;
        }
        int tile = fill / 2;
        boolean white = tile < 7;
        if (fill % 2 == 0) {
            return white ? Color.GHOSTWHITE : Color.BLACK;
        }
        return white ? WHITE_PRESSED : BLACK_PRESSED;
    }
}
