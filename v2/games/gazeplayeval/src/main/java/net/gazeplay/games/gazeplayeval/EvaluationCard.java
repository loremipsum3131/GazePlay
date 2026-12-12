package net.gazeplay.games.gazeplayeval;

import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.scene.Group;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.paint.ImagePattern;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;
import net.gazeplay.games.gazeplayeval.logic.CardLayout;
import net.gazeplay.games.gazeplayeval.logic.CardState;
import net.gazeplay.games.gazeplayeval.logic.EvaluationSettings;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazeRegistration;

/**
 * A picture of an item (v1 {@code PictureCard}): the picture, its gauge and the mark of a picture seen. The gaze
 * target is the picture (v1: the tracker's target was the picture); the gauge and the mark let the pointer through
 * to it, as the v1 mouse handler on the whole card did. Rules in {@link CardState}.
 */
final class EvaluationCard extends Group {

    /** Style class of the cards; the right one also has {@link #WINNER_STYLE}. */
    static final String STYLE = "gazeplayeval-card";
    /** Extra style class of the right picture. */
    static final String WINNER_STYLE = "gazeplayeval-winner";
    /** Style class of the pictures (the gaze targets). */
    static final String PICTURE_STYLE = "gazeplayeval-picture";
    /** Style class of the gauges. */
    static final String GAUGE_STYLE = "gazeplayeval-gauge";
    /** Style class of the marks. */
    static final String MARK_STYLE = "gazeplayeval-mark";

    /** v1 {@code buildProgressIndicator}: "2 cm" gauge, placed for this size. */
    private static final double GAUGE_PLACEMENT_SIZE = 75;

    /** What the board hears from a card. */
    interface Listener {

        /** The card has been seen. */
        void seen(EvaluationCard card);

        /** The card has been chosen. */
        void chosen(EvaluationCard card);
    }

    private final GameContext context;
    private final boolean winner;
    private final EvaluationSettings.Feedback feedback;
    private final Timeline gaugeTimeline;
    private final Listener listener;
    private final CardState state = new CardState();
    private final ImageView picture;
    private final ProgressIndicator gauge;
    private final Rectangle mark;
    private GazeRegistration gaze;

    /**
     * @param image         the picture, or {@code null} when it could not be read (an empty card)
     * @param gaugeTimeline the timeline of this card's place, reused from one item to the next
     */
    EvaluationCard(GameContext context, Image image, CardLayout.Box box, boolean winner, EvaluationSettings settings,
                   Image standardMark, Image framedMark, Timeline gaugeTimeline, Listener listener) {
        this.context = context;
        this.winner = winner;
        this.feedback = settings.feedback();
        this.gaugeTimeline = gaugeTimeline;
        this.listener = listener;
        this.picture = picture(image, box);
        this.gauge = gauge(box);
        this.mark = feedback == EvaluationSettings.Feedback.FRAMED ? framedMark(framedMark, box)
            : standardMark(standardMark, settings.columnar());
        mark.setMouseTransparent(true);
        mark.getStyleClass().add(MARK_STYLE);
        getChildren().addAll(picture, gauge, mark);
        getStyleClass().add(STYLE);
        if (winner) {
            getStyleClass().add(WINNER_STYLE);
        }
    }

    /** Starts listening to the gaze (eye tracker and pointer): entries, moves and exits. */
    void arm() {
        gaze = context.gaze().onGaze(picture, (type, x, y) -> {
            CardState.Gauge change = switch (type) {
                case ENTERED -> state.entered();
                case MOVED -> state.moved();
                case EXITED -> state.exited();
            };
            if (change == CardState.Gauge.START) {
                startGauge();
            } else if (change == CardState.Gauge.STOP) {
                stopGauge();
            }
        });
    }

    boolean winner() {
        return winner;
    }

    boolean seen() {
        return state.seen();
    }

    /** v1 {@code hideProgressIndicator}: the gaze is ignored (a running gauge goes on, as in v1). */
    void ignore() {
        state.ignore();
    }

    /** End of v1 {@code DELAY_BEFORE_SELECTION_TIME}: the gaze counts again. */
    void listen() {
        state.listen();
    }

    /** Shows or hides the picture (hidden during the question; the eye tracker still reaches it, as in v1). */
    void showPicture(boolean shown) {
        picture.setVisible(shown);
    }

    /** v1 {@code setNotifImageRectangle}. */
    void showMark(boolean shown) {
        mark.setVisible(shown);
    }

    /** v1 {@code progressIndicator.setVisible(false)} once the item is answered. */
    void hideGauge() {
        gauge.setVisible(false);
    }

    /**
     * The item is answered: the gaze is ignored and a running gauge stopped and hidden (v1 let it run: a gauge
     * completing after a caregiver's key, or on the other picture, answered the item a second time).
     */
    void endItem() {
        state.ignore();
        gaugeTimeline.stop();
        gaugeTimeline.setOnFinished(null);
        gauge.setVisible(false);
    }

    /** Stops listening to the gaze. */
    void disarm() {
        if (gaze != null) {
            gaze.close();
            gaze = null;
        }
    }

    private void startGauge() {
        gaugeTimeline.stop();
        gaugeTimeline.getKeyFrames().setAll(new KeyFrame(Duration.millis((double) state.gaugeLength().toMillis()),
            new KeyValue(gauge.progressProperty(), 1)));
        gaugeTimeline.setOnFinished(event -> gaugeFull());
        // v1 onEntered: the user's colour and size (PROGRESS_BAR_SIZE % of 100 px), placed for 75 px.
        gauge.setStyle(context.settings().progressBarStyle());
        double size = 100.0 * context.settings().progressBarSize() / 100;
        gauge.setMinWidth(size);
        gauge.setMinHeight(size);
        gauge.setProgress(0);
        gauge.setVisible(true);
        gaugeTimeline.playFromStart();
    }

    private void stopGauge() {
        gaugeTimeline.stop();
        gauge.setVisible(false);
        gauge.setProgress(0);
    }

    private void gaugeFull() {
        if (state.gaugeFull() == CardState.Done.SEEN) {
            // v1 checkedImage, then a new hidden gauge (newProgressIndicator).
            mark.setOpacity(feedback == EvaluationSettings.Feedback.NOTHING ? 0 : 1);
            mark.setVisible(feedback != EvaluationSettings.Feedback.NOTHING);
            gauge.setVisible(false);
            gauge.setProgress(0);
            listener.seen(this);
        } else {
            mark.setVisible(true);
            disarm();
            listener.chosen(this);
        }
    }

    /** v1 {@code createImageView}: the picture keeps its proportions, centred in its box. */
    private static ImageView picture(Image image, CardLayout.Box box) {
        ImageView view = new ImageView(image);
        view.setFitWidth(box.width());
        view.setFitHeight(box.height());
        view.setX(box.x());
        view.setY(box.y());
        if (image != null && image.getWidth() > 0 && image.getHeight() > 0) {
            double reduction = Math.min(box.width() / image.getWidth(), box.height() / image.getHeight());
            view.setTranslateX((box.width() - image.getWidth() * reduction) / 2);
            view.setTranslateY((box.height() - image.getHeight() * reduction) / 2);
        }
        view.setPreserveRatio(true);
        view.getStyleClass().add(PICTURE_STYLE);
        return view;
    }

    /** v1 {@code buildProgressIndicator}: centred in the box (for 75 px), half transparent, hidden. */
    private static ProgressIndicator gauge(CardLayout.Box box) {
        ProgressIndicator indicator = new ProgressIndicator(0);
        indicator.setTranslateX(box.x() + (box.width() - GAUGE_PLACEMENT_SIZE) / 2);
        indicator.setTranslateY(box.y() + (box.height() - GAUGE_PLACEMENT_SIZE) / 2);
        indicator.setMinWidth(GAUGE_PLACEMENT_SIZE);
        indicator.setMinHeight(GAUGE_PLACEMENT_SIZE);
        indicator.setOpacity(0.5);
        indicator.setVisible(false);
        indicator.setMouseTransparent(true);
        indicator.getStyleClass().add(GAUGE_STYLE);
        return indicator;
    }

    /** v1 {@code createNotifImageRectangle}, standard feedback: a small black disc at the top left of the box. */
    private Rectangle standardMark(Image image, boolean columnar) {
        double width = picture.getFitWidth() / 40;
        double height = image.getHeight() / image.getWidth() * width;
        Rectangle rectangle = new Rectangle(width, height);
        rectangle.setFill(new ImagePattern(image));
        rectangle.setX(picture.getX() + 5);
        rectangle.setY(picture.getY() + (columnar ? 15 : 35));
        rectangle.setOpacity(0);
        rectangle.setVisible(false);
        return rectangle;
    }

    /** v1 {@code createNotifImageRectangle}, framed feedback: the red frame fitted in the box (v1: at y = its margin). */
    private static Rectangle framedMark(Image image, CardLayout.Box box) {
        double reduction = Math.min(box.width() / image.getWidth(), box.height() / image.getHeight());
        double width = image.getWidth() * reduction;
        double height = image.getHeight() * reduction;
        Rectangle rectangle = new Rectangle(width, height);
        rectangle.setFill(new ImagePattern(image));
        rectangle.setX(box.x());
        rectangle.setY((box.height() - height) / 2);
        rectangle.setVisible(false);
        return rectangle;
    }
}
