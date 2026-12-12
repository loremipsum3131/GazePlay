package net.gazeplay.games.gazeplayeval;

import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.scene.Node;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import javafx.scene.text.TextAlignment;
import javafx.util.Duration;
import net.gazeplay.games.gazeplayeval.logic.CardLayout;
import net.gazeplay.games.gazeplayeval.logic.Evaluation;
import net.gazeplay.games.gazeplayeval.logic.EvaluationProgress;
import net.gazeplay.games.gazeplayeval.logic.EvaluationReport;
import net.gazeplay.games.gazeplayeval.logic.EvaluationSettings;
import net.gazeplay.sdk.GameContext;

import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * An evaluation, item after item (v1 {@code GazeplayEval} and {@code GazePlayEvalTest}):
 * <ol>
 *   <li>two pictures and the sound "see two pictures"; the mouse is blocked for 2 s (v1 {@code onGameStarted});
 *       each picture is looked at for 500 ms (a mark shows it was seen);</li>
 *   <li>{@code TRANSITION_TIME} later, the pictures are hidden, a white cross appears and the item's sound plays;</li>
 *   <li>after {@code QUESTION_TIME}, or at an arrow key of the caregiver (the only way with the v1 default, no
 *       question time), a bip and the pictures come back; {@code DELAY_BEFORE_SELECTION_TIME} later, a 2 s fixation
 *       chooses one;</li>
 *   <li>{@code TRANSITION_TIME} later, the next item; after the last one, or at the 5th wrong answer in a row, the
 *       results report (evaluations of the user) and the end of the round.</li>
 * </ol>
 * The caregiver's keys: X (right, added manually), C (wrong), V (takes back an item added manually).
 */
final class EvaluationBoard implements EvaluationCard.Listener {

    static final System.Logger LOG = System.getLogger(EvaluationBoard.class.getName());

    /** Style class of the white cross shown during the question. */
    static final String CROSS_STYLE = "gazeplayeval-cross";
    /** Style class of a message (evaluation that cannot be read). */
    static final String MESSAGE_STYLE = "gazeplayeval-message";

    /** v1 {@code onGameStarted(2000)}: the mouse is blocked at the start of each item. */
    private static final Duration MOUSE_BLOCKED = Duration.millis(2000);
    private static final String SEE_TWO_PICTURES_SOUND = "sounds/seeTwoImages.mp3";
    private static final String BIP_SOUND = "sounds/bip.mp3";
    private static final List<KeyCode> ARROW_KEYS = List.of(KeyCode.LEFT, KeyCode.RIGHT, KeyCode.UP, KeyCode.DOWN,
        KeyCode.KP_LEFT, KeyCode.KP_RIGHT, KeyCode.KP_UP, KeyCode.KP_DOWN);

    private final GameContext context;
    private final EvaluationSettings settings;
    private final EvaluationMedia media;
    /** Whether a results report is written (the user's evaluations; never the demonstration). */
    private final boolean reporting;

    private final Timeline transition;
    private final Timeline question;
    private final Timeline input;
    private final Timeline nextItem;
    private final Timeline mouseBlocked;
    private final List<Timeline> gauges = new ArrayList<>();
    private final ImageView cross;
    private final Image standardMark;
    private final Image framedMark;

    private EvaluationProgress progress;
    private final List<EvaluationCard> cards = new ArrayList<>();
    /** Number of the item shown, to ignore the pictures of an item already left. */
    private int itemShown;
    private long startNanos;
    /** v1 {@code ignoreAnyInput} of the keyboard handler: X, C and V ignored. */
    private boolean keysIgnored = true;
    /** v1 {@code goNext}: an arrow key brings the pictures back. */
    private boolean questionAsked;

    EvaluationBoard(GameContext context, EvaluationSettings settings, EvaluationMedia media, boolean reporting) {
        this.context = context;
        this.settings = settings;
        this.media = media;
        this.reporting = reporting;
        this.transition = timeline(settings.transition(), this::askQuestion);
        this.question = timeline(settings.questionTime(), () -> {
            questionAsked = false;
            showPicturesAgain();
        });
        this.input = timeline(settings.delayBeforeSelection(), () -> cards.forEach(EvaluationCard::listen));
        this.nextItem = timeline(settings.transition(), () -> {
            clearItem();
            showItem();
        });
        this.mouseBlocked = timeline(MOUSE_BLOCKED, () -> context.root().setDisable(false));
        for (int i = 0; i < 2; i++) {
            gauges.add(context.scope().animate(new Timeline()));
        }
        this.cross = new ImageView(context.assets().image("images/whiteCross.png"));
        cross.getStyleClass().add(CROSS_STYLE);
        this.standardMark = context.assets().image("images/blackCircle.png");
        this.framedMark = context.assets().image("images/redFrame.png");
    }

    /** Starts the evaluation: the caregiver's keys, then the first item. */
    void start(Evaluation evaluation) {
        progress = new EvaluationProgress(evaluation);
        for (KeyCode arrow : ARROW_KEYS) {
            context.keyboard().onKey(arrow, pressed -> {
                if (pressed && questionAsked) {
                    question.stop();
                    questionAsked = false;
                    showPicturesAgain();
                }
            });
        }
        context.keyboard().onKey(KeyCode.X, pressed -> {
            if (pressed && !keysIgnored) {
                keysIgnored = true;
                transition.stop();
                question.stop();
                answered(progress.addedManually(), cards.getFirst());
            }
        });
        context.keyboard().onKey(KeyCode.C, pressed -> {
            if (pressed && !keysIgnored) {
                keysIgnored = true;
                transition.stop();
                question.stop();
                answered(progress.wrong(), cards.getFirst());
            }
        });
        context.keyboard().onKey(KeyCode.V, pressed -> {
            if (pressed && !keysIgnored) {
                // v1: also stops the transition and the question (the caregiver then answers with X or C).
                transition.stop();
                question.stop();
                progress.takeBack();
            }
        });
        showItem();
    }

    /** Shows a message instead of the evaluation (none chosen, unreadable file). */
    void showMessage(String message) {
        Text text = new Text(message);
        text.getStyleClass().add(MESSAGE_STYLE);
        text.setFont(Font.font(24));
        text.setFill(Color.WHITE);
        text.setTextAlignment(TextAlignment.CENTER);
        text.setWrappingWidth(context.widthProperty().get() * 0.8);
        text.setX(context.widthProperty().get() * 0.1);
        text.setY(context.heightProperty().get() / 2);
        context.root().getChildren().add(text);
    }

    /** v1 {@code launch}: reads the pictures of the current item, then shows them. */
    private void showItem() {
        if (progress.index() == 0) {
            startNanos = System.nanoTime();
        }
        progress.itemShown();
        int item = ++itemShown;
        Evaluation.Item current = progress.item();
        List<CardLayout.Box> boxes = CardLayout.boxes(context.widthProperty().get(), context.heightProperty().get(),
            settings.columnar());
        media.loadSound(current.sound());
        List<Optional<Image>> pictures = new ArrayList<>(List.of(Optional.empty(), Optional.empty()));
        int[] read = {0};
        String[] names = {current.firstPicture(), current.secondPicture()};
        for (int i = 0; i < 2; i++) {
            int index = i;
            CardLayout.Box box = boxes.get(i);
            media.picture(names[i], box.width(), box.height(), picture -> {
                if (picture.isEmpty()) {
                    LOG.log(System.Logger.Level.WARNING, "Picture of the evaluation not found or unreadable: {0}",
                        names[index]);
                }
                pictures.set(index, picture);
                if (++read[0] == 2 && item == itemShown) {
                    showCards(current, boxes, pictures);
                }
            });
        }
    }

    /** v1 {@code startGame}. */
    private void showCards(Evaluation.Item item, List<CardLayout.Box> boxes, List<Optional<Image>> pictures) {
        for (int i = 0; i < 2; i++) {
            boolean winner = (i == 0) == item.firstWins();
            EvaluationCard card = new EvaluationCard(context, pictures.get(i).orElse(null), boxes.get(i), winner,
                settings, standardMark, framedMark, gauges.get(i), this);
            cards.add(card);
            context.root().getChildren().add(card);
            card.arm();
        }
        context.root().setDisable(true);
        mouseBlocked.playFromStart();
        keysIgnored = false;
        context.audio().play(SEE_TWO_PICTURES_SOUND);
    }

    @Override
    public void seen(EvaluationCard card) {
        // v1 checkAllPictureCardChecked
        if (cards.stream().allMatch(EvaluationCard::seen)) {
            transition.playFromStart();
        }
    }

    /** v1 {@code returnOnPictureCards}: the pictures are hidden, a white cross appears and the item's sound plays. */
    private void askQuestion() {
        for (EvaluationCard card : cards) {
            card.ignore();
            card.showPicture(false);
            card.showMark(false);
        }
        if (!context.root().getChildren().contains(cross)) {
            context.root().getChildren().add(cross);
        }
        cross.setX(context.widthProperty().get() / 2 - cross.getImage().getWidth() / 2);
        cross.setY(context.heightProperty().get() / 2 - cross.getImage().getHeight() / 2);
        cross.setVisible(true);
        questionAsked = true;
        if (settings.questionTimeEnabled()) {
            question.playFromStart();
        }
        media.playSound(progress.item().sound());
    }

    /** v1 {@code choicePicturePair}: a bip, the pictures again, and the choice after a delay. */
    private void showPicturesAgain() {
        cross.setVisible(false);
        context.audio().play(BIP_SOUND);
        for (EvaluationCard card : cards) {
            card.ignore();
            card.showPicture(true);
        }
        input.playFromStart();
    }

    @Override
    public void chosen(EvaluationCard card) {
        answered(card.winner() ? progress.correct() : progress.wrong(), card);
    }

    /** v1 {@code onCorrectCardSelected} / {@code onWrongCardSelected} on {@code card}. */
    private void answered(EvaluationProgress.Next next, EvaluationCard card) {
        // Unlike v1, nothing of this item may answer it again: running gauges and delays stop, keys are ignored
        // until the next item.
        keysIgnored = true;
        questionAsked = false;
        transition.stop();
        question.stop();
        input.stop();
        cards.forEach(EvaluationCard::endItem);
        card.hideGauge();
        if (next == EvaluationProgress.Next.ITEM) {
            context.stats().goalReached();
            nextItem.playFromStart();
        } else {
            saveReport();
            context.endRound();
        }
    }

    private void clearItem() {
        for (EvaluationCard card : cards) {
            card.disarm();
        }
        List<Node> nodes = new ArrayList<>(cards);
        nodes.add(cross);
        context.root().getChildren().removeAll(nodes);
        cards.clear();
    }

    /** v1 {@code finalStats}: the results report, when the evaluation asks for one ({@code Output}). */
    private void saveReport() {
        if (!reporting || !progress.evaluation().report()) {
            return;
        }
        java.time.Duration duration = java.time.Duration.ofNanos(System.nanoTime() - startNanos);
        String date = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.LONG, FormatStyle.MEDIUM)
            .withLocale(context.settings().locale())
            .format(ZonedDateTime.now(java.time.ZoneId.systemDefault()));
        List<List<String>> rows = EvaluationReport.rows(progress, date, duration, context.translations()::text);
        context.report().save(rows, outcome -> LOG.log(System.Logger.Level.INFO, "Evaluation report: {0}", outcome));
    }

    private Timeline timeline(java.time.Duration length, Runnable then) {
        return timeline(Duration.millis((double) length.toMillis()), then);
    }

    private Timeline timeline(Duration length, Runnable then) {
        Timeline timeline = new Timeline(new KeyFrame(length));
        timeline.setOnFinished(event -> then.run());
        return context.scope().animate(timeline);
    }
}
