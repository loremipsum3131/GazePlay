package net.gazeplay.games.literacy;

import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.animation.TranslateTransition;
import javafx.geometry.Bounds;
import javafx.scene.Group;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.image.Image;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.paint.ImagePattern;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import javafx.scene.text.TextAlignment;
import net.gazeplay.games.literacy.logic.LettersRound;
import net.gazeplay.games.literacy.logic.PictureLayout;
import net.gazeplay.games.literacy.logic.QuestionLayout;
import net.gazeplay.games.literacy.logic.Voice;
import net.gazeplay.gaze.GazeEventType;
import net.gazeplay.sdk.DwellRegistration;
import net.gazeplay.sdk.DwellSpec;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazeRegistration;

import java.time.Duration;
import java.util.Locale;
import java.util.random.RandomGenerator;

/**
 * v1 {@code literacy.Letters} and {@code Bloc}. Each round: the question ("Choose the Letter: X") is shown and said,
 * stays {@link #QUESTION_LENGTH}, then drops in half that time; the blocks then cover a picture of the user's
 * {@code blocs} folder. A fixation on a block showing the asked letter removes it and says the letter; on another
 * letter, the block slowly dims. The last asked letter removes every block, then the win transition plays and a
 * new round starts.
 */
final class LettersBoard {

    /** v1 {@code QUESTION_LENGTH} default (not among the v2 settings): the question stays this long, then drops. */
    static final Duration QUESTION_LENGTH = Duration.ofSeconds(5);
    /** v1 colour of the gauge: {@code PROGRESS_BAR_COLOR} default (not among the v2 settings). */
    private static final String GAUGE_STYLE = " -fx-progress-color: YELLOW";
    /** v1 font of the question and of the letters (the system default font when it is not installed). */
    private static final String FONT = "Tsukushi A Round Gothic Bold";
    /** v1 picture folder ({@code Utils.getImagesSubdirectory("blocs")}), default images when empty. */
    private static final String PICTURES = "blocs";
    /** v1 {@code onGameStarted(3000)} once the blocks are shown: the game area ignores the mouse meanwhile. */
    private static final Duration MOUSE_GUARD = Duration.ofSeconds(3);
    /** v1: the last block's (invisible) 1 s animation, then {@code playWinTransition(500, …)}. */
    private static final Duration BEFORE_CELEBRATION = Duration.ofSeconds(1);
    private static final Duration CELEBRATION_DELAY = Duration.ofMillis(500);
    /** v1 {@code onWrongBlocSelected}: the block's opacity goes to 0.9 in 2 s. */
    private static final javafx.util.Duration WRONG_DIM = javafx.util.Duration.millis(2000);

    private final GameContext context;
    private final int lines;
    private final int columns;
    private final Voice voice;
    private final Text question = new Text();
    private final TranslateTransition questionDrop = new TranslateTransition();
    private final Rectangle picture = new Rectangle();
    private final Cell[][] cells;
    private LettersRound round;

    LettersBoard(GameContext context, int lines, int columns) {
        this.context = context;
        this.lines = lines;
        this.columns = columns;
        this.voice = Voice.forLocale(context.settings().locale());
        this.cells = new Cell[lines][columns];
    }

    void start() {
        question.getStyleClass().add("literacy-question");
        question.setTextAlignment(TextAlignment.CENTER);
        question.setFill(Color.WHITE);
        question.setMouseTransparent(true);
        questionDrop.setNode(question);
        context.scope().animate(questionDrop);
        picture.getStyleClass().add("literacy-picture");
        for (int i = 0; i < lines; i++) {
            for (int j = 0; j < columns; j++) {
                cells[i][j] = new Cell(i, j);
            }
        }
        newRound();
    }

    /** v1 {@code launch()}. */
    private void newRound() {
        for (Cell[] line : cells) {
            for (Cell cell : line) {
                cell.disarm();
            }
        }
        // v1 gameContext.clear() before each launch().
        context.root().getChildren().clear();
        RandomGenerator random = context.random();
        String mainLetter = LettersRound.pickLetter(random);
        round = null;

        // v1 measures the question in the default font, before giving it its 60 px font.
        question.setFont(Font.getDefault());
        question.setText(context.translations().text("question") + ": " + mainLetter.toUpperCase(Locale.ROOT));
        question.setTranslateY(0);
        question.setOpacity(1);
        Bounds bounds = question.getBoundsInParent();
        double width = context.widthProperty().get();
        double height = context.heightProperty().get();
        QuestionLayout layout = QuestionLayout.of(width, height, bounds.getWidth(), bounds.getHeight());
        context.audio().play(voice.question(mainLetter, random.nextBoolean()));
        question.setX(layout.x());
        question.setY(layout.y());
        question.setFont(new Font(FONT, 60));
        context.root().getChildren().add(question);

        javafx.util.Duration length = javafx.util.Duration.millis((double) QUESTION_LENGTH.toMillis());
        questionDrop.setDuration(length.divide(2));
        questionDrop.setDelay(length);
        questionDrop.setToY(layout.dropY());
        questionDrop.setOnFinished(event -> showBlocks(mainLetter, width, height));
        questionDrop.playFromStart();
    }

    /** v1 {@code fullAnimation.setOnFinished}: the picture, then the blocks above it. */
    private void showBlocks(String mainLetter, double width, double height) {
        question.toFront();
        question.setOpacity(0);

        // v1 setHiddenPicture: full height, natural ratio, centred. Decoded at the area's height; the width bound
        // only stops extreme panoramas from being decoded huge.
        Image image = context.userImages(PICTURES).randomFitting(4 * width, height);
        PictureLayout layout = PictureLayout.of(image.getWidth(), image.getHeight(), width, height);
        picture.setX(layout.x());
        picture.setY(layout.y());
        picture.setWidth(layout.width());
        picture.setHeight(layout.height());
        picture.setFill(new ImagePattern(image));
        context.root().getChildren().add(picture);

        RandomGenerator random = context.random();
        round = LettersRound.generate(lines, columns, mainLetter, random);
        double cellWidth = width / columns;
        double cellHeight = height / lines;
        Duration fixation = context.settings().fixationLength();
        for (int i = 0; i < lines; i++) {
            for (int j = 0; j < columns; j++) {
                Color colour = new Color(random.nextDouble(), random.nextDouble(), random.nextDouble(), 1);
                // width + 1, height + 1: no seam between the blocks (v1). Each block above the previous ones.
                cells[i][j].arm(j * cellWidth, i * cellHeight, cellWidth + 1, cellHeight + 1, colour,
                    round.letterAt(i, j), fixation);
            }
        }

        // v1 onGameStarted(3000): JavaFX does not pick inside a disabled subtree, so only the mouse is held back;
        // the eye tracker reads each node's own flag and is never blocked (same as v1).
        context.root().setDisable(true);
        context.scope().after(MOUSE_GUARD, () -> context.root().setDisable(false));
    }

    private void selected(Cell cell) {
        LettersRound.Outcome outcome = round.select(cell.line, cell.column);
        switch (outcome) {
            case WRONG -> cell.dim();
            case CORRECT -> {
                cell.remove();
                sayLetter(cell);
            }
            case WON -> {
                cell.remove();
                context.stats().goalReached();
                for (Cell[] line : cells) {
                    for (Cell other : line) {
                        other.remove();
                    }
                }
                sayLetter(cell);
                // v1 playWinTransition(500, dispose + clear + launch): a new letter after the transition.
                context.scope().after(BEFORE_CELEBRATION,
                    () -> context.celebrate(CELEBRATION_DELAY, this::newRound));
            }
            case IGNORED -> {
                // Removed block or round over: v1 had removed its listeners.
            }
        }
    }

    /** v1 {@code Bloc.playSound}: the selected letter, by a voice drawn at random. */
    private void sayLetter(Cell cell) {
        context.audio().play(voice.letter(round.letterAt(cell.line, cell.column), context.random().nextBoolean()));
    }

    /** v1 {@code Bloc}: a coloured block with its letter, and its fixation gauge above it. */
    private final class Cell {

        private final int line;
        private final int column;
        private final Group node = new Group();
        private final Rectangle block = new Rectangle();
        private final Text letter = new Text();
        private final StackPane stack = new StackPane(block, letter);
        private final ProgressIndicator gauge = new ProgressIndicator(0);
        /** v1 {@code onWrongBlocSelected}, stopped when the gaze enters or leaves, as the v1 shared timeline. */
        private final Timeline dim;
        private GazeRegistration gaze;
        private DwellRegistration dwell;

        Cell(int line, int column) {
            this.line = line;
            this.column = column;
            node.getStyleClass().add("literacy-cell");
            node.setId("literacy-cell-" + line + "-" + column);
            block.getStyleClass().add("literacy-block");
            block.setId("literacy-block-" + line + "-" + column);
            letter.getStyleClass().add("literacy-letter");
            letter.setFont(new Font(FONT, 250));
            // v1: the eye tracker watched the block only. The letter and the gauge let the mouse through to it,
            // and the stack (as large as a letter taller than the block) does not hide the blocks below it.
            letter.setMouseTransparent(true);
            stack.setPickOnBounds(false);
            gauge.setMouseTransparent(true);
            gauge.setStyle(GAUGE_STYLE);
            gauge.getStyleClass().add("literacy-gauge");
            node.getChildren().addAll(stack, gauge);
            dim = context.scope().animate(
                new Timeline(new KeyFrame(WRONG_DIM, new KeyValue(block.opacityProperty(), 0.9))));
        }

        /** Shows the block for a new round and registers its gaze (a new block in v1, hence a new entry). */
        void arm(double x, double y, double width, double height, Color colour, String shown, Duration fixation) {
            block.setX(x);
            block.setY(y);
            block.setWidth(width);
            block.setHeight(height);
            block.setFill(colour);
            block.setOpacity(1);
            letter.setText(shown.toUpperCase(Locale.ROOT));
            letter.setOpacity(1);
            stack.setLayoutX(x);
            stack.setLayoutY(y);
            gauge.setTranslateX(x + width * 0.25);
            gauge.setTranslateY(y + height * 0.2);
            gauge.setMinWidth(width * 0.5);
            gauge.setMinHeight(width * 0.5);
            gauge.setOpacity(0);
            node.setTranslateX(0);
            node.setOpacity(1);
            context.root().getChildren().add(node);

            // v1 Bloc: a Timeline of FIXATION_LENGTH started at each entry (no start delay), once per visit.
            dwell = context.gaze().onDwell(block, DwellSpec.of(fixation), () -> selected(this));
            gauge.progressProperty().bind(dwell.progressProperty());
            gaze = context.gaze().onGaze(block, (type, localX, localY) -> {
                if (type == GazeEventType.ENTERED) {
                    dim.stop();
                    gauge.setOpacity(1);
                } else if (type == GazeEventType.EXITED) {
                    dim.stop();
                    gauge.setOpacity(0);
                }
            });
        }

        /** v1 {@code onWrongBlocSelected}. */
        void dim() {
            gauge.setOpacity(0);
            dim.playFromStart();
        }

        /** v1 {@code removeBloc}: no more gaze, moved away and transparent. */
        void remove() {
            disarm();
            dim.stop();
            gauge.setOpacity(0);
            letter.setOpacity(0);
            node.setTranslateX(-10000);
            node.setOpacity(0);
        }

        void disarm() {
            if (gaze != null) {
                gaze.close();
                gaze = null;
            }
            if (dwell != null) {
                gauge.progressProperty().unbind();
                dwell.close();
                dwell = null;
            }
        }
    }
}
