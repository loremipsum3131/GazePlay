package net.gazeplay.games.opinions;

import javafx.scene.Group;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import net.gazeplay.games.opinions.logic.ButtonPlacement;
import net.gazeplay.games.opinions.logic.OpinionRound;
import net.gazeplay.gaze.GazeEventType;
import net.gazeplay.sdk.DwellRegistration;
import net.gazeplay.sdk.DwellSpec;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.UserImages;

import java.util.Objects;

/**
 * The v1 screen ({@code OpinionsGame.launch}): the picture, centred and as large as possible, and the answer
 * buttons over it, laid out once from the size of the game area. Every button has the same effect: another picture
 * and one goal. The ten-picture round ends with the win transition, the buttons removed, then the end of the round.
 */
final class OpinionsBoard {

    /** Style class of the answer buttons (the gaze targets). */
    static final String BUTTON_STYLE = "opinions-button";
    /** Style class of the picture. */
    static final String PICTURE_STYLE = "opinions-picture";
    /** Style class of the gauges. */
    static final String GAUGE_STYLE = "opinions-gauge";
    /** The user's folder of pictures (v1 {@code Utils.getImagesSubdirectory("opinions")}). */
    static final String PICTURES_FOLDER = "opinions";
    /** v1 {@code ProgressButton}: opacity of the gauge while the button is looked at. */
    private static final double GAUGE_OPACITY = 0.5;

    private final GameContext context;
    private final OpinionsVariant variant;
    private final OpinionRound round = new OpinionRound();
    private final ImageView picture = new ImageView();
    private final Group buttons = new Group();
    private UserImages pictures;
    private double width;
    private double height;

    OpinionsBoard(GameContext context, OpinionsVariant variant) {
        this.context = context;
        this.variant = variant;
    }

    void start() {
        width = context.widthProperty().get();
        height = context.heightProperty().get();
        pictures = context.userImages(PICTURES_FOLDER);

        // v1 backgroundLayer: the picture fits the game area, keeps its ratio and is centred.
        picture.fitWidthProperty().bind(context.widthProperty());
        picture.fitHeightProperty().bind(context.heightProperty());
        picture.setPreserveRatio(true);
        picture.getStyleClass().add(PICTURE_STYLE);
        BorderPane centred = new BorderPane(picture);
        centred.prefWidthProperty().bind(context.widthProperty());
        centred.prefHeightProperty().bind(context.heightProperty());
        picture.setImage(draw());

        for (ButtonPlacement placement : ButtonPlacement.of(variant, width, height)) {
            buttons.getChildren().add(button(placement));
        }
        context.root().getChildren().addAll(centred, buttons);
    }

    /** v1 {@code ProgressButton} with {@code createAddButtonOpinions}: grey disc, stretched picture, gauge. */
    private StackPane button(ButtonPlacement placement) {
        Circle disc = new Circle(ButtonPlacement.RADIUS, Color.LIGHTGREY);
        double pictureWidth = ButtonPlacement.pictureWidth(width);
        double pictureHeight = ButtonPlacement.pictureHeight(height);
        // Natural size (at most 640 px), as v1: the picture is stretched, and a ratio-preserving decoding would blur it.
        ImageView image = new ImageView(context.assets().image(placement.picture()));
        image.setFitWidth(pictureWidth);
        image.setFitHeight(pictureHeight);
        image.setMouseTransparent(true);

        ProgressIndicator gauge = new ProgressIndicator(0);
        gauge.setMouseTransparent(true);
        gauge.setOpacity(0);
        gauge.setStyle(context.settings().progressBarStyle());
        // v1 sizeProgressIndicator: radius x PROGRESS_BAR_SIZE / 50.
        double gaugeSize = ButtonPlacement.RADIUS * context.settings().progressBarSize() / 50;
        gauge.setMinSize(gaugeSize, gaugeSize);
        gauge.getStyleClass().add(GAUGE_STYLE);

        StackPane button = new StackPane(disc, image, gauge);
        button.setLayoutX(placement.x());
        button.setLayoutY(placement.y());
        button.getStyleClass().add(BUTTON_STYLE);
        button.setId(placement.picture().substring(placement.picture().lastIndexOf('/') + 1).replace(".png", ""));

        // v1 ProgressButton.assignIndicatorUpdatable: 300 ms, then the fixation length, once per visit.
        DwellRegistration dwell = context.gaze().onDwell(button,
            DwellSpec.button(context.settings().fixationLength()), () -> {
                gauge.setOpacity(0);
                answered();
            });
        gauge.progressProperty().bind(dwell.progressProperty());
        // v1: the gauge appears at the entry (before the 300 ms delay) and hides at the exit or at the end.
        context.gaze().onGaze(button, (type, x, y) -> {
            if (type == GazeEventType.ENTERED) {
                gauge.setOpacity(GAUGE_OPACITY);
            } else if (type == GazeEventType.EXITED) {
                gauge.setOpacity(0);
            }
        });
        return button;
    }

    /** v1 event handler shared by the buttons. */
    private void answered() {
        OpinionRound.Answer<Image> answer = round.answer(picture.getImage(), this::draw,
            (first, second) -> Objects.equals(first.getUrl(), second.getUrl()));
        picture.setImage(answer.picture());
        if (answer.roundOver()) {
            // v1 updateScore: the win transition, then the round statistics; the buttons go away at once.
            context.celebrate(context::endRound);
            context.root().getChildren().remove(buttons);
        }
        context.stats().goalReached();
    }

    /** v1 {@code pickRandomImage}: a picture at its natural ratio, decoded no larger than the game area. */
    private Image draw() {
        return pictures.randomFitting(width, height);
    }
}
