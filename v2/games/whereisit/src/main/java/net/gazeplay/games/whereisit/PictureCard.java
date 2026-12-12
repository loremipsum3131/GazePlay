package net.gazeplay.games.whereisit;

import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.scene.Group;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.paint.Color;
import javafx.scene.paint.ImagePattern;
import javafx.scene.shape.Rectangle;
import net.gazeplay.sdk.DwellRegistration;
import net.gazeplay.sdk.DwellSpec;
import net.gazeplay.sdk.GameContext;

/**
 * A card (v1 {@code PictureCard}): the picture, the gauge over it and the cross shown on a wrong choice, in one
 * group that is the gaze target (v1 listened on the group). A card can be chosen once.
 */
final class PictureCard extends Group {

    /** Style class of the cards; their ids are {@code whereisit-card-<index>}. */
    static final String STYLE = "whereisit-card";
    /** Extra style class of the card to find. */
    static final String WINNER_STYLE = "whereisit-card-winner";
    /** Style class of the gauges. */
    static final String GAUGE_STYLE = "whereisit-gauge";
    /** Style class of the transparent area of a card whose picture could not be read. */
    static final String EMPTY_STYLE = "whereisit-empty-card";
    /** Style class of the cross of a wrong choice. */
    static final String ERROR_STYLE = "whereisit-error";

    private final int index;
    private final boolean winner;
    private final ImageView picture;
    private final ProgressIndicator gauge;
    private final Rectangle error;
    private final BooleanProperty selectable = new SimpleBooleanProperty(true);
    private DwellRegistration dwell;

    /**
     * @param image     the picture, or null when it could not be read: the card shows nothing (as v1 showed an
     *                  unreadable picture of the caregiver's folder) but a transparent area of the whole card keeps it
     *                  selectable everywhere, by the mouse (picking) and the eye tracker (bounds)
     * @param stretched whether the picture fills the card (v1 "COLORS" types) instead of keeping its proportions
     */
    PictureCard(int index, boolean winner, Image image, boolean stretched, Image errorImage, double x, double y,
                double width, double height) {
        this.index = index;
        this.winner = winner;
        this.picture = stretched || image == null ? stretchedView(image, x, y, width, height)
            : fittedView(image, x, y, width, height);
        this.gauge = gauge(width, height);
        this.error = error(errorImage);
        if (image == null) {
            Rectangle area = new Rectangle(x, y, width, height);
            area.setFill(Color.TRANSPARENT);
            area.getStyleClass().add(EMPTY_STYLE);
            getChildren().add(area);
        }
        getChildren().addAll(picture, gauge, error);
        getStyleClass().add(STYLE);
        if (winner) {
            getStyleClass().add(WINNER_STYLE);
        }
        setId(STYLE + "-" + index);
    }

    int index() {
        return index;
    }

    boolean winner() {
        return winner;
    }

    ImageView picture() {
        return picture;
    }

    Rectangle error() {
        return error;
    }

    /**
     * Makes the card selectable. v1: a {@code Timeline} of {@code FIXATION_LENGTH} started at each entry (no
     * start delay), stopped at the exit, the gauge shown meanwhile.
     */
    void arm(GameContext context, Runnable chosen) {
        dwell = context.gaze().onDwell(this, DwellSpec.of(context.settings().fixationLength()), chosen);
        gauge.setStyle(context.settings().progressBarStyle());
        gauge.progressProperty().bind(dwell.progressProperty());
        gauge.visibleProperty().bind(dwell.progressProperty().greaterThan(0).and(selectable));
    }

    /** The card was chosen, or the round ends: the gaze is ignored and the gauge hidden from now on. */
    void disarm() {
        selectable.set(false);
        if (dwell != null) {
            dwell.close();
            dwell = null;
        }
    }

    /** v1 {@code createImageView}: the picture keeps its proportions, centred in the card. */
    private static ImageView fittedView(Image image, double x, double y, double width, double height) {
        ImageView view = new ImageView(image);
        view.setFitWidth(width);
        view.setFitHeight(height);
        double reduction = Math.min(width / image.getWidth(), height / image.getHeight());
        view.setX(x);
        view.setY(y);
        view.setTranslateX((width - image.getWidth() * reduction) / 2);
        view.setTranslateY((height - image.getHeight() * reduction) / 2);
        view.setPreserveRatio(true);
        return view;
    }

    /** v1 {@code createStretchedImageView}. */
    private static ImageView stretchedView(Image image, double x, double y, double width, double height) {
        ImageView view = new ImageView(image);
        view.setFitWidth(width);
        view.setFitHeight(height);
        view.setX(x);
        view.setY(y);
        view.setPreserveRatio(false);
        return view;
    }

    /** v1 {@code createErrorImageRectangle}: a third of the card's width, centred, hidden. */
    private Rectangle error(Image image) {
        double width = picture.getFitWidth() / 3;
        double height = image.getHeight() / image.getWidth() * width;
        Rectangle rectangle = new Rectangle(width, height);
        rectangle.setFill(new ImagePattern(image));
        rectangle.setX(picture.getX() + (picture.getFitWidth() - width) / 2);
        rectangle.setY(picture.getY() + (picture.getFitHeight() - height) / 2);
        rectangle.setOpacity(0);
        rectangle.setVisible(false);
        rectangle.getStyleClass().add(ERROR_STYLE);
        return rectangle;
    }

    /** v1 {@code buildProgressIndicator}: half the card, centred, half transparent, hidden until looked at. */
    private ProgressIndicator gauge(double width, double height) {
        ProgressIndicator indicator = new ProgressIndicator(0);
        indicator.setTranslateX(picture.getX() + (width - width / 2) / 2);
        indicator.setTranslateY(picture.getY() + (height - height / 2) / 2);
        indicator.setMinWidth(width / 2);
        indicator.setMinHeight(height / 2);
        indicator.setOpacity(0.5);
        indicator.setVisible(false);
        indicator.getStyleClass().add(GAUGE_STYLE);
        return indicator;
    }
}
