package net.gazeplay.games.order;

import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.image.Image;
import javafx.scene.paint.ImagePattern;
import javafx.scene.shape.Circle;
import net.gazeplay.games.order.logic.OrderRound;
import net.gazeplay.games.order.logic.TargetPlacement;
import net.gazeplay.sdk.DwellRegistration;
import net.gazeplay.sdk.DwellSpec;
import net.gazeplay.sdk.GameContext;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/** The targets of a round, their gauges and the success / failure marks (v1 {@code Order} and {@code Target}). */
final class OrderBoard {

    static final String TARGET_STYLE = "order-target";
    static final String GAUGE_STYLE = "order-gauge";
    static final String SUCCESS_STYLE = "order-success";
    static final String FAIL_STYLE = "order-fail";

    /** v1: a new target every second, scaled by the animation speed. */
    private static final double SPAWN_MILLIS = 1000;
    /** v1: the success / failure mark stays 1 s (not scaled). */
    private static final Duration MARK = Duration.ofSeconds(1);
    /** v1 {@code playWinTransition(20, ...)}. */
    private static final Duration WIN_DELAY = Duration.ofMillis(20);
    /** v1 {@code createProgressIndicator(100)}: fixed size, whatever {@code PROGRESS_BAR_SIZE}. */
    private static final double GAUGE_DIAMETER = 100;

    private final GameContext context;
    private final int count;
    private final List<Target> targets = new ArrayList<>();
    private final List<Node> marks = new ArrayList<>();
    private Image targetImage;
    private Image successImage;
    private Image failImage;
    private OrderRound round;

    OrderBoard(GameContext context, int count) {
        this.context = context;
        this.count = count;
    }

    void start() {
        targetImage = context.assets().image("images/target.png");
        successImage = context.assets().image("images/success.png");
        failImage = context.assets().image("images/fail.png");
        newRound();
    }

    /** v1 {@code restart}: everything is cleared, then the targets appear one by one. */
    private void newRound() {
        for (Target target : targets) {
            target.disarm();
        }
        context.root().getChildren().removeAll(marks);
        targets.forEach(target -> context.root().getChildren().remove(target.node));
        marks.clear();
        targets.clear();
        round = new OrderRound(count);
        // v1: the first target at once (a timeline without key frame ends immediately), the others every second.
        spawn();
    }

    private void spawn() {
        double width = context.widthProperty().get();
        double radius = TargetPlacement.radius(width);
        List<double[]> placed = new ArrayList<>();
        for (Target target : targets) {
            placed.add(new double[] {target.x, target.y});
        }
        double[] centre = TargetPlacement.nextCentre(width, context.heightProperty().get(), radius, placed,
            context.random());
        Target target = new Target(targets.size() + 1, centre[0], centre[1], radius);
        targets.add(target);
        context.root().getChildren().add(target.node);
        if (targets.size() < count) {
            context.scope().after(Duration.ofNanos(Math.round(SPAWN_MILLIS * 1_000_000
                / context.settings().animationSpeedRatio())), this::spawn);
        } else {
            // v1: the targets react only once they have all appeared.
            for (Target each : targets) {
                each.arm();
            }
            context.stats().addGoalsToReach(count);
        }
    }

    /** v1 {@code Order.enter} and {@code handleAnswer}. */
    private void selected(Target target) {
        OrderRound.Outcome outcome = round.select(target.number);
        Circle mark = new Circle(target.x, target.y, target.radius);
        if (outcome.correct()) {
            context.stats().goalReached();
            mark.setFill(new ImagePattern(successImage, 0, 0, 1, 1, true));
            mark.getStyleClass().add(SUCCESS_STYLE);
        } else {
            mark.setFill(new ImagePattern(failImage, 0, 0, 1, 1, true));
            mark.getStyleClass().add(FAIL_STYLE);
            disarmAll();
        }
        marks.add(mark);
        context.root().getChildren().add(mark);
        target.disarm();
        context.root().getChildren().remove(target.node);
        context.scope().after(MARK, () -> {
            context.root().getChildren().remove(mark);
            marks.remove(mark);
            if (!outcome.correct()) {
                newRound();
            }
        });
        if (outcome.won()) {
            disarmAll();
            context.celebrate(WIN_DELAY, this::newRound);
        }
    }

    private void disarmAll() {
        for (Target target : targets) {
            target.disarm();
        }
    }

    /** v1 {@code Target}: a disc and its gauge, numbered in the order of appearance. */
    private final class Target {
        private final int number;
        private final double x;
        private final double y;
        private final double radius;
        private final Group node = new Group();
        private final ProgressIndicator gauge = new ProgressIndicator(0);
        private DwellRegistration dwell;

        Target(int number, double x, double y, double radius) {
            this.number = number;
            this.x = x;
            this.y = y;
            this.radius = radius;
            Circle disc = new Circle(x, y, radius);
            disc.setFill(new ImagePattern(targetImage, 0, 0, 1, 1, true));
            // v1: the gauge, transparent but part of the target, at (x - 50, y - 50), 90 px wide.
            gauge.setTranslateX(x - GAUGE_DIAMETER / 2);
            gauge.setTranslateY(y - GAUGE_DIAMETER / 2);
            gauge.setMinWidth(GAUGE_DIAMETER * 0.9);
            gauge.setMinHeight(GAUGE_DIAMETER * 0.9);
            gauge.setOpacity(0);
            gauge.setStyle(context.settings().progressBarStyle());
            gauge.getStyleClass().add(GAUGE_STYLE);
            node.getStyleClass().add(TARGET_STYLE);
            node.setId(TARGET_STYLE + "-" + number);
            node.getChildren().addAll(disc, gauge);
        }

        /** v1 {@code addEvent}: a Timeline of FIXATION_LENGTH started at each entry (no start delay). */
        void arm() {
            dwell = context.gaze().onDwell(node, DwellSpec.of(context.settings().fixationLength()),
                () -> selected(this));
            gauge.progressProperty().bind(dwell.progressProperty());
            // v1: shown (opacity 1) from the entry, hidden at the exit and when the fixation completes. Opacity, not
            // visibility: the invisible gauge still belongs to the target's hit zone, as in v1.
            gauge.opacityProperty().bind(javafx.beans.binding.Bindings.when(dwell.progressProperty().greaterThan(0)
                .and(dwell.progressProperty().lessThan(1))).then(1.0).otherwise(0.0));
        }

        /** v1 {@code removeEvent}. */
        void disarm() {
            if (dwell != null) {
                gauge.progressProperty().unbind();
                gauge.opacityProperty().unbind();
                gauge.setOpacity(0);
                dwell.close();
                dwell = null;
            }
        }
    }
}
