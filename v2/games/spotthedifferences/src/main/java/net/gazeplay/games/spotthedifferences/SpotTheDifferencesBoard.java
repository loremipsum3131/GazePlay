package net.gazeplay.games.spotthedifferences;

import javafx.geometry.Pos;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import javafx.scene.text.TextAlignment;
import net.gazeplay.games.spotthedifferences.logic.BoardLayout;
import net.gazeplay.games.spotthedifferences.logic.DifferenceGaze;
import net.gazeplay.games.spotthedifferences.logic.Puzzle;
import net.gazeplay.games.spotthedifferences.logic.Puzzles;
import net.gazeplay.games.spotthedifferences.logic.Score;
import net.gazeplay.gaze.GazeEventType;
import net.gazeplay.sdk.DwellRegistration;
import net.gazeplay.sdk.DwellSpec;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazeRegistration;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * The v1 screen ({@code SpotTheDifferences}): the two pictures side by side at the top, the texts below them, the
 * "next" button at the bottom, and an invisible red circle on each difference of both pictures. Looking at one
 * circle of a difference for a second shows both circles, plays a sound and counts a goal; the last difference
 * ends the round with the win transition. The "next" button shows the next puzzle at any time.
 */
final class SpotTheDifferencesBoard {

    /** Style class of the difference circles (the gaze targets). */
    static final String DIFFERENCE_STYLE = "spot-difference";
    /** Style class of the left and right pictures. */
    static final String PICTURE_STYLE = "spot-picture";
    /** Style class of the score text. */
    static final String SCORE_STYLE = "spot-score";
    /** Id prefix of the circles on the left picture, followed by the index of the difference. */
    static final String LEFT_ID = "left-";
    /** Id prefix of the circles on the right picture, followed by the index of the difference. */
    static final String RIGHT_ID = "right-";
    /** Id of the "next" button. */
    static final String NEXT_ID = "spot-next";
    /** Style class of the gauge of the "next" button. */
    static final String GAUGE_STYLE = "spot-gauge";

    private static final String SOUND = "sounds/ding.mp3";
    private static final String NEXT_IMAGE = "images/next.png";
    /** v1 {@code playWinTransition(200, ...)}. */
    private static final Duration WIN_DELAY = Duration.ofMillis(200);
    /** v1 {@code ProgressButton}: opacity of the gauge while the button is looked at. */
    private static final double GAUGE_OPACITY = 0.5;
    /**
     * Radius of the v1 {@code ProgressButton} disc: never set by this game, so the disc is invisible and the gauge
     * gets a minimum size of 0 ({@code sizeProgressIndicator}: radius x size / 50).
     */
    private static final double NEXT_DISC_RADIUS = 0;

    private final GameContext context;
    private final ImageView leftImage = new ImageView();
    private final ImageView rightImage = new ImageView();
    private final BorderPane borderPane = new BorderPane();
    private final Text scoreText = new Text(0, 50, "");
    private final List<Circle> circles = new ArrayList<>();
    private final List<GazeRegistration> registrations = new ArrayList<>();
    private StackPane nextButton;
    private double width;
    private double height;
    private int currentPuzzle;
    private Score score;

    SpotTheDifferencesBoard(GameContext context) {
        this.context = context;
    }

    /** v1 constructor, then {@code launch()}. */
    void start() {
        width = context.widthProperty().get();
        height = context.heightProperty().get();

        GridPane gridPane = new GridPane();
        borderPane.setCenter(gridPane);
        gridPane.setMinWidth(width / 2);
        gridPane.setHgap(BoardLayout.GAP);
        gridPane.setAlignment(Pos.CENTER);

        leftImage.setPreserveRatio(true);
        leftImage.getStyleClass().add(PICTURE_STYLE);
        gridPane.add(leftImage, 0, 0);
        rightImage.setPreserveRatio(true);
        rightImage.getStyleClass().add(PICTURE_STYLE);
        gridPane.add(rightImage, 1, 0);

        VBox texts = new VBox();
        borderPane.setBottom(texts);

        scoreText.setTextAlignment(TextAlignment.CENTER);
        scoreText.setFill(Color.WHITE);
        scoreText.setFont(new Font(70));
        scoreText.setWrappingWidth(width);
        scoreText.getStyleClass().add(SCORE_STYLE);

        Text findText = text(context.translations().text("text.spotAll"));
        Text foundText = text(context.translations().text("text.differencesFound")
            + context.translations().text("text.colon"));
        texts.getChildren().addAll(findText, foundText, scoreText);

        nextButton = nextButton();
        launch();
    }

    private Text text(String value) {
        Text text = new Text(0, 50, value);
        text.setTextAlignment(TextAlignment.CENTER);
        text.setFill(Color.WHITE);
        text.setFont(new Font(50));
        text.setWrappingWidth(width);
        return text;
    }

    /** v1 {@code ProgressButton} with the "next" picture, {@code assignIndicatorUpdatable(event -> launch())}. */
    private StackPane nextButton() {
        Circle disc = new Circle(NEXT_DISC_RADIUS, Color.LIGHTGREY);
        double size = height / 8;
        ImageView image = new ImageView(context.assets().image(NEXT_IMAGE, size, size));
        image.setFitHeight(size);
        image.setFitWidth(size);
        image.setMouseTransparent(true);

        ProgressIndicator gauge = new ProgressIndicator(0);
        gauge.setMouseTransparent(true);
        gauge.setOpacity(0);
        gauge.setStyle(context.settings().progressBarStyle());
        double gaugeSize = NEXT_DISC_RADIUS * context.settings().progressBarSize() / 50;
        gauge.setMinSize(gaugeSize, gaugeSize);
        gauge.getStyleClass().add(GAUGE_STYLE);

        StackPane button = new StackPane(disc, image, gauge);
        button.setId(NEXT_ID);
        button.setLayoutX(width / 2 - size / 2);
        button.setLayoutY(height - 1.1 * size);

        // v1 ProgressButton.assignIndicatorUpdatable: 300 ms, then the fixation length, once per visit.
        DwellRegistration dwell = context.gaze().onDwell(button,
            DwellSpec.button(context.settings().fixationLength()), () -> {
                gauge.setOpacity(0);
                launch();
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

    /** v1 {@code launch()}: shows the next puzzle. */
    private void launch() {
        // v1 gameContext.clear(), then the pictures, texts and button again: only the previous circles go away.
        registrations.forEach(GazeRegistration::close);
        registrations.clear();
        context.root().getChildren().removeAll(circles);
        circles.clear();
        if (!context.root().getChildren().contains(borderPane)) {
            context.root().getChildren().addAll(borderPane, nextButton);
        }

        Puzzle puzzle = Puzzles.ALL.get(currentPuzzle);
        currentPuzzle = Puzzles.next(currentPuzzle);

        BoardLayout layout = BoardLayout.of(width, height, puzzle.imageWidth(), puzzle.imageHeight());
        // Decoded at the size shown (half the screen), not at their 1725 px: 12 MB each otherwise.
        double shown = Math.ceil(layout.fitSize());
        leftImage.setImage(context.assets().image(puzzle.leftImage(), shown, shown));
        rightImage.setImage(context.assets().image(puzzle.rightImage(), shown, shown));
        for (ImageView picture : List.of(leftImage, rightImage)) {
            if (layout.fitWidth()) {
                picture.setFitWidth(layout.fitSize());
            } else {
                picture.setFitHeight(layout.fitSize());
            }
        }

        for (Puzzle.Difference difference : puzzle.differences()) {
            createDifference(layout.left(difference), layout.right(difference), circles.size() / 2);
        }

        score = new Score(puzzle.differences().size());
        scoreText.setText(score.text());
        context.stats().addGoalsToReach(score.total());
    }

    /** v1 {@code createDifference}: a circle on each picture; finding either shows both. */
    private void createDifference(BoardLayout.Circle left, BoardLayout.Circle right, int index) {
        Circle leftCircle = circle(left);
        leftCircle.setId(LEFT_ID + index);
        Circle rightCircle = circle(right);
        rightCircle.setId(RIGHT_ID + index);
        Runnable found = () -> {
            leftCircle.setOpacity(1);
            rightCircle.setOpacity(1);
            differenceFound();
        };
        watch(leftCircle, found);
        watch(rightCircle, found);
    }

    /** v1 {@code Difference}: an invisible circle with a red outline, on top of everything. */
    private Circle circle(BoardLayout.Circle position) {
        Circle circle = new Circle(position.centerX(), position.centerY(), position.radius(), Color.TRANSPARENT);
        circle.setStrokeWidth(5);
        circle.setStroke(Color.RED);
        circle.setOpacity(0);
        circle.getStyleClass().add(DIFFERENCE_STYLE);
        circles.add(circle);
        context.root().getChildren().add(circle);
        return circle;
    }

    /** v1 {@code Difference} event handler: ignored once the difference is shown. */
    private void watch(Circle circle, Runnable found) {
        DifferenceGaze gaze = new DifferenceGaze();
        registrations.add(context.gaze().onGaze(circle, (type, x, y) -> {
            if (circle.getOpacity() != 0) {
                return;
            }
            long now = System.nanoTime() / 1_000_000;
            switch (type) {
                case ENTERED -> gaze.entered(now);
                case EXITED -> gaze.exited();
                case MOVED -> {
                    if (gaze.moved(now)) {
                        found.run();
                    }
                }
            }
        }));
    }

    /** v1 {@code differenceFound()}. */
    private void differenceFound() {
        boolean last = score.found();
        scoreText.setText(score.text());
        context.stats().goalReached();
        if (last) {
            context.celebrate(WIN_DELAY, context::endRound);
        }
        context.audio().play(SOUND);
    }
}
