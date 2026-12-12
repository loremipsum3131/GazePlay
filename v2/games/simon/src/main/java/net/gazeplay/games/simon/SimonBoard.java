package net.gazeplay.games.simon;

import javafx.animation.KeyFrame;
import javafx.animation.PauseTransition;
import javafx.animation.Timeline;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.image.ImageView;
import javafx.scene.paint.Color;
import javafx.scene.shape.Arc;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Font;
import javafx.util.Duration;
import net.gazeplay.games.simon.logic.ComputerTurn;
import net.gazeplay.games.simon.logic.Notes;
import net.gazeplay.games.simon.logic.Pad;
import net.gazeplay.games.simon.logic.SimonRules;
import net.gazeplay.gaze.GazeEventType;
import net.gazeplay.sdk.DwellRegistration;
import net.gazeplay.sdk.DwellSpec;
import net.gazeplay.sdk.GameContext;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * The Simon board (v1 {@code Borne} and {@code Bouton}): four quarter-disc pads around a black cross, the gauges,
 * the right/wrong pictures and, in multiplayer, whose turn it is. Same geometry as v1 (fixed sizes around the
 * centre of the game area). The computer's turn is played by one timeline built from {@link ComputerTurn}
 * (created once, reused at every turn) instead of the v1 16 ms loop; the pads are disabled during that turn, as
 * in v1.
 */
final class SimonBoard {

    /** Style class of the pads; their ids are {@code simon-pad-<PAD>}. */
    static final String PAD_STYLE = "simon-pad";
    /** Style class of the gauges; their ids are {@code simon-gauge-<PAD>}. */
    static final String GAUGE_STYLE = "simon-gauge";
    /** Id of the picture shown after a right turn. */
    static final String RIGHT_ID = "simon-right";
    /** Id of the picture shown after a wrong turn. */
    static final String WRONG_ID = "simon-wrong";
    /** Id of the multiplayer label. */
    static final String PLAYER_ID = "simon-player";

    /** v1 opacity of a pad lit by the computer. */
    static final double LIT_OPACITY = 0.6;
    /** v1 opacity of a pad looked at by the player. */
    static final double LOOKED_OPACITY = 0.8;

    /** v1 {@code Borne.radius}. */
    private static final double RADIUS = 400;
    /** v1 size of the gauges ({@code createProgressIndicator(150, 150)}). */
    private static final double GAUGE_SIZE = 150;

    private final GameContext context;
    private final SimonVariant variant;
    private final SimonRules rules;
    private final Map<Pad, String> notes;
    private final Map<Pad, Arc> pads = new EnumMap<>(Pad.class);
    private final Map<Pad, ProgressIndicator> gauges = new EnumMap<>(Pad.class);
    private final ImageView right;
    private final ImageView wrong;
    private final Label playerLabel = new Label();
    /** The computer's turn, rebuilt from {@link ComputerTurn#plan} at each turn. */
    private final Timeline computerTurn;
    /** v1 {@code playSuccessAnimation}: the right or wrong picture for 2 s. */
    private final PauseTransition feedback;
    private boolean over;

    SimonBoard(GameContext context, SimonVariant variant) {
        this.context = context;
        this.variant = variant;
        // v1 order of the draws: the notes of the pads, then the first pad of the sequence.
        this.notes = Notes.draw(context.random());
        this.rules = new SimonRules(variant.mode(), variant.noteLimit(), context.random());
        this.right = new ImageView(context.assets().image("images/right.png"));
        this.wrong = new ImageView(context.assets().image("images/wrong.png"));
        this.computerTurn = context.scope().animate(new Timeline());
        this.feedback = context.scope().animate(new PauseTransition(toFx(ComputerTurn.FEEDBACK)));
    }

    void start() {
        double width = context.widthProperty().get();
        double height = context.heightProperty().get();
        double centreX = width / 2;
        double centreY = height / 2;

        Rectangle background = new Rectangle(0, 0, width, height);
        background.setFill(Color.WHITE);
        context.root().getChildren().add(background);

        // v1: each Bouton added its gauge to the game area when created (red, green, yellow, blue).
        for (Pad pad : Pad.values()) {
            ProgressIndicator gauge = gauge(pad, centreX, centreY);
            gauges.put(pad, gauge);
            context.root().getChildren().add(gauge);
        }

        Circle ring = new Circle(centreX, centreY, RADIUS, Color.TRANSPARENT);
        ring.setStroke(Color.BLACK);
        ring.setStrokeWidth(15);
        context.root().getChildren().add(ring);

        // v1 order of the pads in the game area: top right, top left, bottom right, bottom left.
        addPad(Pad.RED, centreX, centreY, 0, Color.RED);
        addPad(Pad.GREEN, centreX, centreY, 90, Color.web("2FDF3C"));
        addPad(Pad.BLUE, centreX, centreY, 270, Color.web("2FB4DF"));
        addPad(Pad.YELLOW, centreX, centreY, 180, Color.YELLOW);

        Rectangle centre = new Rectangle(centreX - 150, centreY - 150, 300, 300);
        centre.setArcWidth(200);
        centre.setArcHeight(200);
        Rectangle vertical = new Rectangle(centreX - 50, centreY - 400, 100, 800);
        Rectangle horizontal = new Rectangle(centreX - 400, centreY - 50, 800, 100);
        context.root().getChildren().addAll(centre, vertical, horizontal);

        // v1: natural size (its prefWidth/prefHeight calls had no effect), corner 80 px above left of the centre.
        for (ImageView picture : List.of(right, wrong)) {
            picture.setX(centreX - 80);
            picture.setY(centreY - 80);
            picture.setOpacity(0);
            context.root().getChildren().add(picture);
        }
        right.setId(RIGHT_ID);
        wrong.setId(WRONG_ID);
        feedback.setOnFinished(event -> {
            right.setOpacity(0);
            wrong.setOpacity(0);
        });

        if (variant.mode() == SimonRules.Mode.MULTIPLAYER) {
            playerLabel.setId(PLAYER_ID);
            playerLabel.setFont(new Font("Arial", 50));
            playerLabel.setStyle("-fx-text-fill: gray ;");
            context.root().getChildren().add(playerLabel);
        }

        if (rules.sequence().isEmpty()) {
            // Copy mode: the player starts; v1 never disabled the pads before its first turn.
            return;
        }
        startComputerTurn();
    }

    private void addPad(Pad pad, double centreX, double centreY, double startAngle, Color colour) {
        Arc arc = new Arc(centreX, centreY, RADIUS - 5, RADIUS - 5, startAngle, 90);
        arc.setType(ArcType.ROUND);
        arc.setFill(colour);
        arc.getStyleClass().add(PAD_STYLE);
        arc.setId(PAD_STYLE + "-" + pad);
        pads.put(pad, arc);
        context.root().getChildren().add(arc);

        ProgressIndicator gauge = gauges.get(pad);
        // v1: a Timeline of FIXATION_LENGTH, without start delay, started at each entry and stopped at the exit.
        DwellRegistration dwell = context.gaze().onDwell(arc, DwellSpec.of(context.settings().fixationLength()),
            () -> entered(pad));
        gauge.progressProperty().bind(dwell.progressProperty());
        context.gaze().onGaze(arc, (type, x, y) -> {
            if (type == GazeEventType.ENTERED) {
                // v1 initTimer.
                arc.setOpacity(LOOKED_OPACITY);
                gauge.toFront();
                gauge.setOpacity(1);
            } else if (type == GazeEventType.EXITED) {
                stopGauge(pad);
            }
        });
    }

    /** v1 {@code createProgressIndicator}: 150 px gauge in the middle of its pad, shown only while looked at. */
    private ProgressIndicator gauge(Pad pad, double centreX, double centreY) {
        ProgressIndicator gauge = new ProgressIndicator(0);
        boolean left = pad == Pad.GREEN || pad == Pad.YELLOW;
        boolean top = pad == Pad.GREEN || pad == Pad.RED;
        gauge.setTranslateX(centreX + (left ? -250 : 150));
        gauge.setTranslateY(centreY + (top ? -250 : 150));
        gauge.setMouseTransparent(true);
        gauge.setMinWidth(GAUGE_SIZE);
        gauge.setMinHeight(GAUGE_SIZE);
        gauge.setOpacity(0);
        gauge.setStyle(context.settings().progressBarStyle());
        gauge.getStyleClass().add(GAUGE_STYLE);
        gauge.setId(GAUGE_STYLE + "-" + pad);
        return gauge;
    }

    /** v1 {@code stopTimer}: the gauge hidden, the pad back to normal unless disabled. */
    private void stopGauge(Pad pad) {
        Arc arc = pads.get(pad);
        if (!arc.isDisable()) {
            arc.setOpacity(1);
        }
        gauges.get(pad).setOpacity(0);
    }

    /** The player's fixation on {@code pad} completed: its note, then the turn is evaluated when complete. */
    private void entered(Pad pad) {
        if (over) {
            return;
        }
        context.audio().play(sound(pad));
        stopGauge(pad);
        rules.play(pad).ifPresent(result -> {
            // v1 playSuccessAnimation.
            right.setOpacity(result.success() ? 1 : 0);
            wrong.setOpacity(result.success() ? 0 : 1);
            feedback.playFromStart();
            if (result.gameOver()) {
                finish();
            } else {
                startComputerTurn();
            }
        });
    }

    /** The pads disabled, whose turn it is (multiplayer), then the sequence played (see {@link ComputerTurn}). */
    private void startComputerTurn() {
        setPadsDisabled(true);
        if (variant.mode() == SimonRules.Mode.MULTIPLAYER) {
            int player = rules.currentPlayer();
            if (player != 0) {
                playerLabel.setText(context.translations().text(player == 1 ? "player.one.turn" : "player.two.turn"));
            }
        }
        List<Pad> sequence = rules.sequence();
        List<KeyFrame> frames = new ArrayList<>();
        for (ComputerTurn.Step step : ComputerTurn.plan(sequence.size())) {
            Duration at = toFx(step.at());
            frames.add(switch (step.kind()) {
                case NOTE_ON -> new KeyFrame(at, event -> playNote(sequence.get(step.index())));
                case NOTE_OFF -> new KeyFrame(at, event -> pads.get(sequence.get(step.index())).setOpacity(1));
                case PLAYER_TURN -> new KeyFrame(at, event -> setPadsDisabled(false));
            });
        }
        computerTurn.stop();
        computerTurn.getKeyFrames().setAll(frames);
        computerTurn.playFromStart();
    }

    /** v1 {@code playSongAnimation}. */
    private void playNote(Pad pad) {
        context.audio().play(sound(pad));
        pads.get(pad).setOpacity(LIT_OPACITY);
    }

    private void setPadsDisabled(boolean disabled) {
        for (Arc arc : pads.values()) {
            arc.setDisable(disabled);
        }
    }

    /** v1 {@code endGame}: the game area emptied, then the end of the round. */
    private void finish() {
        over = true;
        computerTurn.stop();
        feedback.stop();
        context.root().getChildren().clear();
        context.endRound();
    }

    private String sound(Pad pad) {
        return "sounds/" + notes.get(pad) + ".mp3";
    }

    private static Duration toFx(java.time.Duration duration) {
        return Duration.millis((double) duration.toMillis());
    }
}
