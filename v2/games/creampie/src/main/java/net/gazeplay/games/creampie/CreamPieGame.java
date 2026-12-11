package net.gazeplay.games.creampie;

import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.scene.Group;
import javafx.scene.image.ImageView;
import javafx.scene.paint.Color;
import javafx.scene.paint.ImagePattern;
import javafx.scene.shape.Arc;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.Circle;
import javafx.scene.shape.StrokeLineCap;
import javafx.util.Duration;
import net.gazeplay.games.creampie.logic.TargetPlacement;
import net.gazeplay.sdk.DwellRegistration;
import net.gazeplay.sdk.DwellSpec;
import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;
import net.gazeplay.sdk.NoVariant;
import net.gazeplay.sdk.UserImages;

/**
 * Cream pie (v1 {@code Creampie}): a portrait appears; looking at it for the fixation length makes the hand
 * at the bottom throw a pie at it; the portrait spins away and another one appears elsewhere.
 * Gameplay identical to v1 ({@code creampie.CreamPie}, {@code Target}, {@code Hand}).
 */
@GazePlayGame(id = "creampie", legacyName = "Creampie", category = GameCategory.ACTION_REACTION, absolutePriority = 2)
public final class CreamPieGame implements Game<NoVariant> {

    private static final Duration THROW = Duration.millis(2000);
    private static final String MISSILE_SOUND = "sounds/missile.mp3";

    private GameContext context;
    private UserImages portraits;
    private final Group target = new Group();
    private final Circle portrait = new Circle();
    /** v1 hit zone: the ProgressPortrait's square bounds (pickOnBounds), 2r x 2r, not only the disc. */
    private final javafx.scene.shape.Rectangle hitArea = new javafx.scene.shape.Rectangle();
    private final Arc gauge = new Arc();
    private final Hand hand = new Hand();
    private Timeline spin;
    private double radius;
    private double centreX;
    private double centreY;
    /** True while the pie flies and the portrait spins: a new fixation must not count (v1 onUse). */
    private final javafx.beans.property.BooleanProperty inUse = new javafx.beans.property.SimpleBooleanProperty();

    @Override
    public void start(GameContext gameContext, NoVariant variant) {
        this.context = gameContext;
        this.portraits = context.userImages("portraits");
        // v1: the target radius is the user's element size.
        this.radius = context.settings().elementSize();
        target.getStyleClass().add("creampie-target");
        gauge.setType(ArcType.OPEN);
        gauge.setFill(null);
        gauge.setStroke(Color.WHITE);
        gauge.setStrokeLineCap(StrokeLineCap.ROUND);
        gauge.setStrokeWidth(Math.max(6, radius * 0.12));
        gauge.setOpacity(0.5);
        gauge.setStartAngle(90);
        gauge.setMouseTransparent(true);
        gauge.radiusXProperty().bind(portrait.radiusProperty().multiply(0.8));
        gauge.radiusYProperty().bind(portrait.radiusProperty().multiply(0.8));
        gauge.centerXProperty().bind(portrait.centerXProperty());
        gauge.centerYProperty().bind(portrait.centerYProperty());
        hitArea.setFill(Color.TRANSPARENT);
        hitArea.xProperty().bind(portrait.centerXProperty().subtract(portrait.radiusProperty()));
        hitArea.yProperty().bind(portrait.centerYProperty().subtract(portrait.radiusProperty()));
        hitArea.widthProperty().bind(portrait.radiusProperty().multiply(2));
        hitArea.heightProperty().bind(portrait.radiusProperty().multiply(2));
        // v1 ignored the gaze while the pie flies (inuse = false): disabled meanwhile, so a fixation started on
        // the spinning portrait cannot complete on the next one (GAZE-COMPAT: re-armed only after leaving).
        hitArea.disableProperty().bind(inUse);
        target.getChildren().addAll(portrait, gauge, hitArea);

        hand.load(context);
        context.root().getChildren().addAll(target, hand.node());
        context.scope().listen(context.widthProperty(), (o, a, b) -> hand.placeAtBottom(context));
        context.scope().listen(context.heightProperty(), (o, a, b) -> hand.placeAtBottom(context));
        hand.placeAtBottom(context);

        spin = context.scope().animate(new Timeline());
        spin.setOnFinished(event -> {
            inUse.set(false);
            placeTarget();
            context.stats().addGoalsToReach(1);
        });

        // v1 assignIndicatorUpdatable: no start delay, the user's fixation length.
        DwellRegistration dwell = context.gaze().onDwell(hitArea, DwellSpec.of(context.settings().fixationLength()),
            this::hit);
        gauge.lengthProperty().bind(dwell.progressProperty().multiply(-360));
        // Hidden once full: after a hit the fixation only re-arms when the gaze leaves (v1 showed nothing).
        gauge.visibleProperty().bind(dwell.progressProperty().greaterThan(0)
            .and(dwell.progressProperty().lessThan(1)).and(inUse.not()));

        placeTarget();
        context.stats().addGoalsToReach(1);
    }

    private void placeTarget() {
        double[] centre = TargetPlacement.nextCentre(context.widthProperty().get(), context.heightProperty().get(),
            radius, context.random());
        centreX = centre[0];
        centreY = centre[1];
        portrait.setRadius(radius);
        portrait.setCenterX(radius);
        portrait.setCenterY(radius);
        portrait.setRotate(0);
        target.setLayoutX(centreX - radius);
        target.setLayoutY(centreY - radius);
        target.setVisible(true);
        // Decoded for the largest size reached while spinning (1.6 x the radius).
        double size = 2 * radius * 1.6;
        portrait.setFill(new ImagePattern(portraits.random(size, size), 0, 0, 1, 1, true));
    }

    private void hit() {
        if (inUse.get()) {
            return;
        }
        inUse.set(true);
        context.stats().goalReached();
        double grown = radius * 1.6;
        // v1: the portrait grows to 1.6 r around its centre, spins three times and disappears in 2 s.
        spin.stop();
        spin.getKeyFrames().setAll(new KeyFrame(THROW,
            new KeyValue(portrait.radiusProperty(), grown),
            new KeyValue(portrait.centerXProperty(), grown),
            new KeyValue(portrait.centerYProperty(), grown),
            new KeyValue(target.layoutXProperty(), centreX - grown),
            new KeyValue(target.layoutYProperty(), centreY - grown),
            new KeyValue(portrait.rotateProperty(), portrait.getRotate() + 360 * 3),
            new KeyValue(target.visibleProperty(), false)));
        spin.playFromStart();
        hand.throwPieAt(centreX, centreY);
        context.audio().play(MISSILE_SOUND);
    }

    /** The hand holding the pie, at the bottom centre of the screen (v1 {@code Hand}). */
    private static final class Hand {
        /** v1 sizes: pie 40 px, hand 100 px; the pie grows to 200 px when thrown. */
        private static final double PIE_SIZE = 40;
        private static final double HAND_SIZE = 100;

        private final Group node = new Group();
        private ImageView hand;
        private ImageView pie;
        private Timeline throwing;
        private double handX;
        private double handY;
        private double pieX;
        private double pieY;

        void load(GameContext context) {
            hand = new ImageView(context.assets().image("images/hand.png"));
            pie = new ImageView(context.assets().image("images/pie.png"));
            for (ImageView view : new ImageView[] {hand, pie}) {
                view.setPreserveRatio(true);
                view.setMouseTransparent(true);
            }
            setSizes(HAND_SIZE, PIE_SIZE);
            node.getChildren().addAll(pie, hand);
            node.setMouseTransparent(true);
            throwing = context.scope().animate(new Timeline());
            throwing.setOnFinished(event -> reset());
        }

        Group node() {
            return node;
        }

        void placeAtBottom(GameContext context) {
            double width = context.widthProperty().get();
            double height = context.heightProperty().get();
            handX = (width - HAND_SIZE) / 2;
            handY = height - HAND_SIZE;
            pieX = (width - PIE_SIZE) / 2;
            pieY = height - HAND_SIZE;
            if (throwing.getStatus() != javafx.animation.Animation.Status.RUNNING) {
                reset();
            }
        }

        void throwPieAt(double targetX, double targetY) {
            throwing.stop();
            // v1: the hand shrinks in 200 ms while the pie flies, grows to 200 px and turns once in 2 s.
            throwing.getKeyFrames().setAll(
                new KeyFrame(Duration.millis(200),
                    new KeyValue(hand.fitWidthProperty(), PIE_SIZE),
                    new KeyValue(hand.fitHeightProperty(), PIE_SIZE)),
                new KeyFrame(THROW,
                    new KeyValue(pie.translateXProperty(), targetX - HAND_SIZE),
                    new KeyValue(pie.translateYProperty(), targetY - HAND_SIZE),
                    new KeyValue(pie.fitWidthProperty(), HAND_SIZE * 2),
                    new KeyValue(pie.fitHeightProperty(), HAND_SIZE * 2),
                    new KeyValue(pie.rotateProperty(), pie.getRotate() + 360)));
            throwing.playFromStart();
        }

        private void reset() {
            setSizes(HAND_SIZE, PIE_SIZE);
            hand.setTranslateX(handX);
            hand.setTranslateY(handY);
            pie.setTranslateX(pieX);
            pie.setTranslateY(pieY);
        }

        private void setSizes(double handSize, double pieSize) {
            hand.setFitWidth(handSize);
            hand.setFitHeight(handSize);
            pie.setFitWidth(pieSize);
            pie.setFitHeight(pieSize);
        }
    }
}
