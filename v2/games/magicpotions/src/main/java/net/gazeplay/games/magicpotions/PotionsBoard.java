package net.gazeplay.games.magicpotions;

import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.PauseTransition;
import javafx.animation.Timeline;
import javafx.animation.TranslateTransition;
import javafx.collections.ObservableList;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.effect.DropShadow;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.paint.ImagePattern;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Ellipse;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;
import net.gazeplay.games.magicpotions.logic.Brew;
import net.gazeplay.games.magicpotions.logic.Hue;
import net.gazeplay.games.magicpotions.logic.PotionMix;
import net.gazeplay.games.magicpotions.logic.Primary;
import net.gazeplay.games.magicpotions.logic.TableLayout;
import net.gazeplay.gaze.GazeEventType;
import net.gazeplay.sdk.DwellRegistration;
import net.gazeplay.sdk.DwellSpec;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazeRegistration;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The customer, the potions and the cauldron (v1 {@code MagicPotions}, {@code Potion}, {@code Client},
 * {@code Explosion}). As in v1, every round rebuilds the scene with new nodes (so a gaze resting where a potion
 * appears enters it); the animations are created once and reused.
 * <p>
 * Gaze, as in v1: each potion is a v1 {@code ProgressButton} (300 ms, then the fixation length). Once chosen, a
 * potion is disabled for the rest of the round. While a potion is poured (4 s), the three potion groups are
 * disabled, as v1 disabled the {@code Potion} parents: the mouse ignores the potions, while the eye tracker,
 * which only looks at the button's own flag in v1 as in v2, can still choose another one. At the end of a round
 * every potion is disabled and hidden.
 */
final class PotionsBoard {

    /** Style class of the potion buttons (the gaze targets); their ids are {@code potion-<colour>}. */
    static final String POTION_STYLE = "potion";
    /** Style class of the gauges; their ids are {@code potion-gauge-<colour>}. */
    static final String GAUGE_STYLE = "potion-gauge";
    /** Style class of the disc of the requested colour, behind the customer. */
    static final String REQUEST_STYLE = "potion-request";
    /** Style class of the cauldron's content. */
    static final String BREW_STYLE = "potion-brew";
    /** Style class of the explosion. */
    static final String EXPLOSION_STYLE = "potion-explosion";

    static final String CUSTOMER_IMAGE = "images/Biboule-Client.png";
    static final String CAULDRON_IMAGE = "images/mixingPot.png";
    static final String BACKGROUND_IMAGE = "images/background-potions.jpg";
    static final String EXPLOSION_IMAGE = "images/explosion.gif";
    static final String EXPLOSION_SOUND = "sounds/explosion.mp3";

    /** v1 {@code TranslateTransition}: 2 s to the cauldron, 2 s back, whatever the animation speed. */
    static final Duration POUR = Duration.seconds(2);
    /** v1: the colour is in the cauldron when the potion reaches it (an {@code AnimationTimer} counting 2 s). */
    static final Duration TASTE = POUR;
    /** v1: the explosion fades out in 4 s, then a new round. */
    static final Duration EXPLOSION_FADE = Duration.seconds(4);
    /** v1 {@code ProgressButton}: gauge shown at half opacity from the entry. */
    private static final double GAUGE_OPACITY = 0.5;
    /** v1: a chosen potion stays at 30 % opacity. */
    private static final double CHOSEN_OPACITY = 0.3;

    private final GameContext context;
    /** v1 read the size of the game area once, when the game was created. */
    private final TableLayout layout;
    private final Map<Primary, TranslateTransition> pours = new EnumMap<>(Primary.class);
    private final Map<Primary, PauseTransition> tastes = new EnumMap<>(Primary.class);
    private final Timeline fade;
    private final Map<Primary, Group> potions = new EnumMap<>(Primary.class);
    private final Map<Primary, StackPane> buttons = new EnumMap<>(Primary.class);
    private final List<GazeRegistration> registrations = new ArrayList<>();

    private Brew brew;
    private Ellipse brewColour;
    private Rectangle cauldron;
    private double cauldronWidth;

    PotionsBoard(GameContext context) {
        this.context = context;
        this.layout = new TableLayout(context.widthProperty().get(), context.heightProperty().get());
        for (Primary colour : Primary.values()) {
            pours.put(colour, context.scope().animate(new TranslateTransition(POUR)));
            tastes.put(colour, context.scope().animate(new PauseTransition(TASTE)));
        }
        this.fade = context.scope().animate(new Timeline());
    }

    void start() {
        newRound();
    }

    /** v1 {@code launch}, also called after a clear of the game area at the end of each round. */
    private void newRound() {
        for (Primary colour : Primary.values()) {
            pours.get(colour).stop();
            tastes.get(colour).stop();
        }
        fade.stop();
        registrations.forEach(GazeRegistration::close);
        registrations.clear();
        potions.clear();
        buttons.clear();
        ObservableList<Node> children = context.root().getChildren();
        children.clear();

        if (context.settings().backgroundEnabled()) {
            Rectangle background = new Rectangle(0, 0, (int) layout.width(), (int) layout.height());
            background.widthProperty().bind(context.widthProperty());
            background.heightProperty().bind(context.heightProperty());
            background.setFill(new ImagePattern(context.assets().image(BACKGROUND_IMAGE)));
            children.add(background);
        }

        // The customer, with the requested colour seen through the transparent bubble of the picture.
        Image customerPicture = context.assets().image(CUSTOMER_IMAGE);
        double customerWidth = customerPicture.getWidth();
        double customerHeight = customerPicture.getHeight();
        brew = new Brew(PotionMix.random(context.random()));
        Circle request = new Circle(layout.requestCentreX(), layout.requestCentreY(customerHeight),
            layout.requestRadius(customerHeight));
        request.setFill(color(brew.request().hue()));
        request.getStyleClass().add(REQUEST_STYLE);
        Rectangle customer = new Rectangle(layout.customerX(customerWidth), TableLayout.CUSTOMER_Y, customerWidth,
            customerHeight);
        customer.setFill(new ImagePattern(customerPicture, 0, 0, 1, 1, true));
        children.addAll(request, customer);

        // v1 order of the potions in the scene: blue, red, yellow.
        for (Primary colour : List.of(Primary.BLUE, Primary.RED, Primary.YELLOW)) {
            children.add(potion(colour));
        }

        Image cauldronPicture = context.assets().image(CAULDRON_IMAGE);
        cauldronWidth = cauldronPicture.getWidth();
        double cauldronHeight = cauldronPicture.getHeight();
        cauldron = new Rectangle(layout.cauldronX(), layout.cauldronY(cauldronHeight), cauldronWidth,
            cauldronHeight);
        cauldron.setFill(new ImagePattern(cauldronPicture, 0, 0, 1, 1, true));
        brewColour = new Ellipse(layout.brewCentreX(cauldronWidth), layout.brewCentreY(cauldronHeight),
            layout.brewRadiusX(cauldronHeight), layout.brewRadiusY(cauldronWidth));
        brewColour.setFill(color(Hue.WHITE));
        brewColour.getStyleClass().add(BREW_STYLE);
        children.addAll(brewColour, cauldron);

        context.stats().addGoalsToReach(1);
    }

    /**
     * v1 {@code Potion}: a group holding a {@code ProgressButton}, i.e. an invisible circle (radius never set), the
     * picture fitted in its box with a drop shadow, and the gauge.
     */
    private Group potion(Primary colour) {
        String name = colour.name().toLowerCase(Locale.ROOT);
        ImageView picture = new ImageView(context.assets().image(pictureOf(colour)));
        picture.setFitWidth(layout.potionWidth());
        picture.setFitHeight(layout.potionHeight());
        picture.setPreserveRatio(true);
        DropShadow shadow = new DropShadow();
        shadow.setColor(Color.BLACK);
        shadow.setWidth(10);
        shadow.setHeight(10);
        shadow.setOffsetX(5);
        shadow.setOffsetY(5);
        shadow.setRadius(3);
        picture.setEffect(shadow);
        picture.setMouseTransparent(true);

        ProgressIndicator gauge = new ProgressIndicator(0);
        gauge.setMouseTransparent(true);
        gauge.setOpacity(0);
        gauge.setStyle(context.settings().progressBarStyle());
        // v1 sizeProgressIndicator: radius x PROGRESS_BAR_SIZE / 50, with a radius of 0.
        gauge.setMinSize(0, 0);
        gauge.getStyleClass().add(GAUGE_STYLE);
        gauge.setId(GAUGE_STYLE + "-" + name);

        Circle circle = new Circle();
        circle.setFill(Color.LIGHTGREY);
        StackPane button = new StackPane(circle, picture, gauge);
        button.setTranslateX(layout.potionX(colour));
        button.setTranslateY(layout.potionY());
        button.getStyleClass().add(POTION_STYLE);
        button.setId(POTION_STYLE + "-" + name);

        // v1 ProgressButton.assignIndicatorUpdatable: 300 ms, then the fixation length.
        DwellRegistration dwell = context.gaze().onDwell(button,
            DwellSpec.button(context.settings().fixationLength()), () -> chosen(colour));
        gauge.progressProperty().bind(dwell.progressProperty());
        // v1: the gauge appears at the entry (before the 300 ms delay) and hides at the exit, while in use.
        GazeRegistration shown = context.gaze().onGaze(button, (type, x, y) -> {
            if (button.isDisable()) {
                return;
            }
            if (type == GazeEventType.ENTERED) {
                gauge.setOpacity(GAUGE_OPACITY);
            } else if (type == GazeEventType.EXITED) {
                gauge.setOpacity(0);
            }
        });
        registrations.add(dwell);
        registrations.add(shown);

        Group potion = new Group(button);
        potions.put(colour, potion);
        buttons.put(colour, button);
        return potion;
    }

    /** v1 {@code Potion.buildEvent}: the potion is poured into the cauldron, then goes back to its place. */
    private void chosen(Primary colour) {
        StackPane button = buttons.get(colour);
        button.lookup("." + GAUGE_STYLE).setOpacity(0);
        // v1 ProgressButton.disable(), then 30 % opacity: the potion cannot be chosen again this round.
        button.setDisable(true);
        button.setOpacity(CHOSEN_OPACITY);
        potions.values().forEach(potion -> potion.setDisable(true));

        TranslateTransition pour = pours.get(colour);
        pour.stop();
        pour.setNode(button);
        pour.setToX(layout.pourX(cauldronWidth));
        pour.setCycleCount(2);
        pour.setAutoReverse(true);
        pour.setOnFinished(event -> potions.values().forEach(potion -> potion.setDisable(false)));
        pour.playFromStart();

        PauseTransition taste = tastes.get(colour);
        taste.setOnFinished(event -> tasted(colour));
        taste.playFromStart();
    }

    /** v1: when the potion reaches the cauldron, its colour is added to the mixture. */
    private void tasted(Primary colour) {
        if (brew.over()) {
            // v1: the pending pours stop once the round has ended.
            return;
        }
        switch (brew.pour(colour)) {
            case WRONG -> exploded(colour);
            case MIXED -> mixed();
            case MISSING -> context.stats().addGoalsToReach(1);
        }
        brew.cauldron().ifPresent(hue -> brewColour.setFill(color(hue)));
    }

    /** v1 {@code onMixAchieved}: one point, the potions vanish, the win transition, then a new round. */
    private void mixed() {
        brewColour.setFill(color(brew.request().hue()));
        context.stats().goalReached();
        disablePotions();
        context.celebrate(this::newRound);
    }

    /**
     * v1 {@code onWrongPotionSelected}: the potions vanish, the cauldron is replaced by an explosion that fades out
     * in 4 s, then a new round.
     */
    private void exploded(Primary colour) {
        buttons.get(colour).setStyle(" -fx-progress-color: red;");
        disablePotions();

        Image picture = context.assets().image(EXPLOSION_IMAGE);
        double width = context.widthProperty().get();
        double height = context.heightProperty().get();
        TableLayout now = new TableLayout(width, height);
        Rectangle explosion = new Rectangle(now.explosionX(picture.getWidth()), now.explosionY(picture.getHeight()),
            picture.getWidth(), picture.getHeight());
        explosion.setFill(new ImagePattern(picture));
        explosion.getStyleClass().add(EXPLOSION_STYLE);
        if (context.settings().rewardSoundEnabled()) {
            context.audio().play(EXPLOSION_SOUND);
        }
        context.root().getChildren().add(explosion);
        context.root().getChildren().removeAll(cauldron, brewColour);

        fade.getKeyFrames().setAll(new KeyFrame(EXPLOSION_FADE, new KeyValue(explosion.opacityProperty(), 0)));
        fade.setOnFinished(event -> newRound());
        fade.playFromStart();
    }

    /** v1 {@code ProgressButton.disable()} on the three potions: hidden and ignoring the gaze. */
    private void disablePotions() {
        for (StackPane button : buttons.values()) {
            button.setOpacity(0);
            button.setDisable(true);
        }
    }

    private static String pictureOf(Primary colour) {
        return switch (colour) {
            case RED -> "images/potionRed.png";
            case YELLOW -> "images/potionYellow.png";
            case BLUE -> "images/potionBlue.png";
        };
    }

    /** The v1 JavaFX colour constant of {@code hue}. */
    static Color color(Hue hue) {
        return switch (hue) {
            case WHITE -> Color.WHITE;
            case RED -> Color.RED;
            case YELLOW -> Color.YELLOW;
            case BLUE -> Color.BLUE;
            case ORANGE -> Color.ORANGE;
            case GREEN -> Color.GREEN;
            case PURPLE -> Color.PURPLE;
            case BLACK -> Color.BLACK;
        };
    }
}
