package net.gazeplay.games.dice;

import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.geometry.Pos;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import javafx.scene.text.TextAlignment;
import javafx.util.Duration;
import net.gazeplay.games.dice.logic.DiceLayout;
import net.gazeplay.games.dice.logic.DiceTable;
import net.gazeplay.games.dice.logic.DieRoll;
import net.gazeplay.gaze.GazeEventType;
import net.gazeplay.sdk.BackgroundStyle;
import net.gazeplay.sdk.DwellRegistration;
import net.gazeplay.sdk.DwellSpec;
import net.gazeplay.sdk.GameContext;

/**
 * The v1 screen ({@code Dice}): the dice in a row in the middle, the roll button at the bottom, the total at the
 * top. Looking at the button (v1 {@code ProgressButton.assignIndicatorUpdatable}: 300 ms, then the fixation
 * length) throws all the dice and counts a goal, unless they are still rolling; the total fades in over 2 s once
 * they are at rest. Laid out once from the size of the game area, as in v1.
 *
 * <p>v1 also wrapped each die in a {@code ProgressPane} meant to throw it alone when looked at, but never
 * registered those panes with the gaze manager (and their mouse handlers are commented out): they never reacted.
 * They are not ported, so the behaviour stays that of v1.
 */
final class DiceBoard {

    static final String BUTTON_STYLE_CLASS = "dice-roll-button";
    static final String TOTAL_STYLE_CLASS = "dice-total";
    static final String GAUGE_STYLE_CLASS = "dice-gauge";
    private static final String BUTTON_IMAGE = "images/roll.png";
    /** v1 colour of the gauge: {@code PROGRESS_BAR_COLOR} default (not among the v2 settings). */
    private static final String GAUGE_STYLE = " -fx-progress-color: YELLOW";
    /** v1: opacity of the gauge while the button is looked at. */
    private static final double GAUGE_OPACITY = 0.5;
    private static final Duration TOTAL_FADE_IN = Duration.seconds(2);

    private final GameContext context;
    private final DiceTable table;
    private final DieView[] dice;
    private final Text total = new Text();
    private final ProgressIndicator gauge = new ProgressIndicator(0);
    private final Timeline showTotal;

    DiceBoard(GameContext context, int count) {
        this.context = context;
        this.table = new DiceTable(count);
        this.dice = new DieView[count];
        this.showTotal = context.scope().animate(new Timeline(
            new KeyFrame(TOTAL_FADE_IN, new KeyValue(total.opacityProperty(), 1))));
    }

    void start() {
        double width = context.widthProperty().get();
        double height = context.heightProperty().get();
        int count = table.count();

        GridPane row = new GridPane();
        row.setMinSize(width, height);
        row.setHgap(DiceLayout.gap(width, count));
        row.setAlignment(Pos.CENTER);
        float halfEdge = DiceLayout.dieHalfEdge(width, height, count);
        for (int i = 0; i < count; i++) {
            dice[i] = new DieView(context, halfEdge);
            row.add(new BorderPane(dice[i].node()), i, 0);
        }

        total.setX(0);
        total.setY(DiceLayout.totalBaseline(height));
        total.setTextAlignment(TextAlignment.CENTER);
        total.setFill(context.settings().backgroundStyle() == BackgroundStyle.LIGHT ? Color.BLACK : Color.WHITE);
        total.setFont(new Font(DiceLayout.totalFontSize(height)));
        total.setWrappingWidth(width);
        total.getStyleClass().add(TOTAL_STYLE_CLASS);

        StackPane button = rollButton(width, height);
        context.root().getChildren().addAll(row, total, button);
    }

    /** v1 {@code ProgressButton}: an invisible circle (radius never set), the picture, the gauge. */
    private StackPane rollButton(double width, double height) {
        Circle circle = new Circle();
        circle.setFill(Color.LIGHTGREY);
        double size = DiceLayout.buttonSize(height);
        ImageView picture = new ImageView(context.assets().image(BUTTON_IMAGE, size, size));
        picture.setFitWidth(size);
        picture.setFitHeight(size);
        picture.setMouseTransparent(true);
        gauge.setMouseTransparent(true);
        gauge.setOpacity(0);
        gauge.setStyle(GAUGE_STYLE);
        // v1 sizeProgressIndicator: radius x PROGRESS_BAR_SIZE / 50, with a radius of 0.
        gauge.setMinSize(0, 0);
        gauge.getStyleClass().add(GAUGE_STYLE_CLASS);

        StackPane button = new StackPane(circle, picture, gauge);
        button.setLayoutX(DiceLayout.buttonX(width, height));
        button.setLayoutY(DiceLayout.buttonY(height));
        button.getStyleClass().add(BUTTON_STYLE_CLASS);

        DwellRegistration dwell = context.gaze().onDwell(button,
            DwellSpec.button(context.settings().fixationLength()), this::buttonLookedAt);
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

    private void buttonLookedAt() {
        gauge.setOpacity(0);
        DieRoll[] rolls = table.roll(context.random());
        if (rolls.length == 0) {
            // v1: a fixation that ends while the dice roll does nothing.
            return;
        }
        total.setOpacity(0);
        for (int i = 0; i < rolls.length; i++) {
            // v1: the total appears when the first die is at rest (all the dice take the same time).
            dice[i].play(rolls[i], i == 0 ? this::showTotal : null);
        }
        context.stats().goalReached();
    }

    /** v1 {@code addUp}. */
    private void showTotal() {
        total.setText(Integer.toString(table.settle()));
        total.setOpacity(0);
        showTotal.playFromStart();
    }
}
