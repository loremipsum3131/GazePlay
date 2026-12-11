package net.gazeplay.games.egg;

import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.scene.Group;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.image.Image;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.ImagePattern;
import javafx.scene.shape.Rectangle;
import net.gazeplay.games.egg.logic.Hatching;
import net.gazeplay.sdk.DwellRegistration;
import net.gazeplay.sdk.DwellSpec;
import net.gazeplay.sdk.GameContext;

import java.time.Duration;

/**
 * The egg in the centre of the screen and its gauge (v1 {@code Egg}): three stacked pictures (the hatched
 * picture, hidden, under the cracked shell, under the intact shell). Looking at the egg for the fixation length
 * cracks it one step further; the last step hatches it, then the win transition plays and the round ends.
 */
final class EggBoard {

    /** v1 colour of the gauge: {@code PROGRESS_BAR_COLOR} default (not among the v2 settings). */
    private static final String GAUGE_STYLE = " -fx-progress-color: YELLOW";
    private static final String CRACK_SOUND = "sounds/1.mp3";
    private static final String HATCH_SOUND = "sounds/2.mp3";
    /** v1: pause between the hatching and the win transition. */
    private static final Duration BEFORE_CELEBRATION = Duration.ofSeconds(2);

    private final GameContext context;
    private final Hatching hatching;
    private final StackPane cards = new StackPane();
    /** v1 image3: the hatched picture, also the gaze target (the shells above it ignore the mouse). */
    private final Rectangle picture = new Rectangle();
    /** v1 image2. */
    private final Rectangle crackedShell = new Rectangle();
    /** v1 image1. */
    private final Rectangle intactShell = new Rectangle();
    private final ProgressIndicator gauge = new ProgressIndicator(0);
    private final BooleanProperty accepting = new SimpleBooleanProperty(true);

    private EggBoard(GameContext context, EggVariant variant) {
        this.context = context;
        this.hatching = new Hatching(variant.steps(), variant.shrink());
    }

    /**
     * Builds and starts the game.
     *
     * @param personalized {@code true}: the hatched picture is one of the user's {@code blocs} images (v1
     *                     {@code PersonalizeEggGame}); {@code false}: the chick
     */
    static void play(GameContext context, EggVariant variant, boolean personalized) {
        new EggBoard(context, variant).start(personalized);
    }

    private void start(boolean personalized) {
        double height = context.heightProperty().get() / 2;
        double width = 3 * height / 4;

        intactShell.setFill(new ImagePattern(context.assets().image("images/egg1.jpg"), 0, 0, 1, 1, true));
        intactShell.setMouseTransparent(true);
        intactShell.getStyleClass().add("egg-intact-shell");
        crackedShell.setFill(new ImagePattern(context.assets().image("images/egg2.jpg"), 0, 0, 1, 1, true));
        crackedShell.setMouseTransparent(true);
        crackedShell.getStyleClass().add("egg-cracked-shell");
        Image hatched = personalized
            // v1: ImageUtils.createImageLibrary(<images>/blocs) + pickRandomImage(), stretched to the egg.
            ? context.userImages("blocs").random(width, height)
            : context.assets().image("images/egg3.jpg");
        picture.setFill(new ImagePattern(hatched, 0, 0, 1, 1, true));
        picture.setOpacity(0);
        picture.getStyleClass().add("egg-target");

        cards.getChildren().addAll(picture, crackedShell, intactShell);

        gauge.setOpacity(0.5);
        gauge.setMouseTransparent(true);
        gauge.setStyle(GAUGE_STYLE);
        gauge.getStyleClass().add("egg-gauge");

        context.root().getChildren().add(new Group(cards, gauge));
        layout();
        context.scope().listen(context.widthProperty(), (o, a, b) -> layout());
        context.scope().listen(context.heightProperty(), (o, a, b) -> layout());

        // v1 Egg: a Timeline of FIXATION_LENGTH started at each entry (no start delay), once per visit.
        DwellRegistration dwell = context.gaze().onDwell(picture,
            DwellSpec.of(context.settings().fixationLength()), this::fixationCompleted);
        gauge.progressProperty().bind(dwell.progressProperty());
        // v1: shown (opacity 0.5) from the entry while the egg has not hatched, hidden at the exit and at the hatch.
        gauge.visibleProperty().bind(dwell.progressProperty().greaterThan(0).and(accepting));

        context.stats().addGoalsToReach(1);
    }

    /** v1 bindings: the egg is half the screen high, 3:4, centred; the gauge is half the egg wide. */
    private void layout() {
        double height = context.heightProperty().get() / 2;
        double width = 3 * height / 4;
        for (Rectangle rectangle : new Rectangle[] {picture, crackedShell, intactShell}) {
            rectangle.setWidth(width);
            rectangle.setHeight(height);
        }
        cards.setPrefSize(width, height);
        double x = context.widthProperty().get() / 2 - width / 2;
        double y = context.heightProperty().get() / 2 - height / 2;
        cards.setLayoutX(x);
        cards.setLayoutY(y);
        gauge.setMinSize(width / 2, width / 2);
        gauge.setTranslateX(x + width / 2 / 2);
        gauge.setTranslateY(y + height / 2 / 2);
    }

    private void fixationCompleted() {
        switch (hatching.fixationCompleted()) {
            case CRACK -> {
                context.stats().goalReached();
                intactShell.setOpacity(hatching.topShellOpacity());
                for (Rectangle shell : new Rectangle[] {intactShell, crackedShell}) {
                    shell.setScaleX(hatching.shellScale());
                    shell.setScaleY(hatching.shellScale());
                }
                context.stats().addGoalsToReach(1);
                context.audio().play(CRACK_SOUND);
            }
            case HATCH -> {
                accepting.set(false);
                crackedShell.setOpacity(0);
                picture.setOpacity(1);
                context.stats().goalReached();
                context.audio().play(HATCH_SOUND);
                context.scope().after(BEFORE_CELEBRATION, () -> context.celebrate(context::endRound));
            }
            case NONE -> {
                // Already hatched: v1 ignored further fixations.
            }
        }
    }
}
