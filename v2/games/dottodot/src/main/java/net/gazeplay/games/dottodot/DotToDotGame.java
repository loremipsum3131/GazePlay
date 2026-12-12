package net.gazeplay.games.dottodot;

import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Line;
import javafx.scene.text.Text;
import net.gazeplay.games.dottodot.logic.DotRules;
import net.gazeplay.games.dottodot.logic.Figures;
import net.gazeplay.gaze.GazeEventType;
import net.gazeplay.sdk.BackgroundStyle;
import net.gazeplay.sdk.DwellRegistration;
import net.gazeplay.sdk.DwellSpec;
import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;
import net.gazeplay.sdk.GazeRegistration;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * Dot to dot (v1 {@code dottodot.DotToDot}): numbered dots; looking at them in the order of their numbers draws the
 * lines of a figure, which the first dot closes. Then the win transition and another figure. Gameplay identical to
 * v1.
 */
@GazePlayGame(id = "dottodot", legacyName = "DotToDot", category = {GameCategory.LOGIC_MATHS, GameCategory.SELECTION},
    absolutePriority = 1, variants = DotToDotVariant.class)
public final class DotToDotGame implements Game<DotToDotVariant> {

    static final String DOT_STYLE = "dottodot-dot";
    static final String LINE_STYLE = "dottodot-line";
    static final String GAUGE_STYLE = "dottodot-gauge";

    /** v1 {@code playWinTransition(500, ...)}. */
    private static final Duration WIN_DELAY = Duration.ofMillis(500);
    private static final double BIG_RADIUS = 60;
    private static final double SMALL_RADIUS = 10;
    /** v1: the gauge is 5 small radii wide. */
    private static final double GAUGE_SIZE = SMALL_RADIUS * 5;

    private GameContext context;
    private DotRules rules;
    private final List<StackPane> shapes = new ArrayList<>();
    private final List<Node> nodes = new ArrayList<>();
    private final List<GazeRegistration> registrations = new ArrayList<>();

    @Override
    public void start(GameContext gameContext, DotToDotVariant variant) {
        this.context = gameContext;
        this.rules = new DotRules(variant.dynamic());
        newFigure();
    }

    /** v1 {@code launch}: a figure of the level, chosen at random among its five. */
    private void newFigure() {
        registrations.forEach(GazeRegistration::close);
        registrations.clear();
        context.root().getChildren().removeAll(nodes);
        nodes.clear();
        shapes.clear();

        int level = rules.chooseLevel(context.random());
        int[][] dots = Figures.dots(level, context.random().nextInt(Figures.PER_LEVEL));
        double ratioX = context.widthProperty().get() / Figures.REFERENCE_WIDTH;
        double ratioY = context.heightProperty().get() / Figures.REFERENCE_HEIGHT;
        List<Group> dotNodes = new ArrayList<>();
        for (int i = 0; i < dots.length; i++) {
            double x = ratioX * dots[i][0];
            double y = ratioY * dots[i][1];
            dotNodes.add(createDot(i + 1, x, y));
        }
        // v1: all the dots are added once created.
        context.root().getChildren().addAll(dotNodes);
        nodes.addAll(dotNodes);
        rules.newFigure(dots.length);
        // v1 counted the figure twice in the goals to reach (launch and createDots).
        context.stats().addGoalsToReach(1);
        context.stats().addGoalsToReach(1);
    }

    private Group createDot(int number, double x, double y) {
        Circle small = new Circle(SMALL_RADIUS);
        small.setFill(Color.STEELBLUE);
        Circle big = new Circle(BIG_RADIUS);
        big.setFill(Color.STEELBLUE);
        big.setOpacity(0.2);
        StackPane shape = new StackPane(big, small);
        shape.setPrefSize(2 * BIG_RADIUS, 2 * BIG_RADIUS);
        shape.setLayoutX(x - BIG_RADIUS);
        shape.setLayoutY(y - BIG_RADIUS);
        shapes.add(shape);

        Text label = new Text(x - 70, y, Integer.toString(number));
        label.setStyle("-fx-font-size: 60");
        label.setFill(context.settings().backgroundStyle() == BackgroundStyle.LIGHT ? Color.BLACK : Color.WHITE);
        label.setMouseTransparent(true);

        ProgressIndicator gauge = new ProgressIndicator(0);
        gauge.setPrefSize(GAUGE_SIZE, GAUGE_SIZE);
        // v1 position: (x - 35, y - 35), slightly off the centre of the dot.
        gauge.setLayoutX(x - BIG_RADIUS - GAUGE_SIZE / 2 + 50);
        gauge.setLayoutY(y - BIG_RADIUS - GAUGE_SIZE / 2 + 50);
        gauge.setOpacity(0);
        gauge.setMouseTransparent(true);
        gauge.setStyle(context.settings().progressBarStyle());
        gauge.getStyleClass().add(GAUGE_STYLE);

        Group dot = new Group(shape, label, gauge);
        dot.getStyleClass().add(DOT_STYLE);
        dot.setId(DOT_STYLE + "-" + number);

        // v1: a Timeline of FIXATION_LENGTH started at each entry (no start delay); the gauge shows from the entry
        // to the exit, full once the fixation is complete.
        DwellRegistration dwell = context.gaze().onDwell(dot, DwellSpec.of(context.settings().fixationLength()),
            () -> selected(number));
        gauge.progressProperty().bind(dwell.progressProperty());
        GazeRegistration visits = context.gaze().onGaze(dot, (type, localX, localY) -> {
            if (type == GazeEventType.ENTERED) {
                gauge.setOpacity(1);
            } else if (type == GazeEventType.EXITED) {
                gauge.setOpacity(0);
            }
        });
        registrations.add(dwell);
        registrations.add(visits);
        return dot;
    }

    /** v1 {@code drawTheLine}. */
    private void selected(int number) {
        switch (rules.select(number)) {
            case LINE -> {
                join(number - 1, number);
                turnRed(number);
            }
            case FIRST_AGAIN -> turnRed(number);
            case CLOSED -> {
                join(shapes.size(), 1);
                turnRed(number);
                context.stats().goalReached();
                context.celebrate(WIN_DELAY, this::newFigure);
            }
            case FAIL, IGNORED -> {
                // v1: a failure is only counted (dynamic level); nothing changes on screen.
            }
        }
    }

    /** v1 {@code nextDot}: an indigo line between the centres of two dots, over everything. */
    private void join(int from, int to) {
        Line line = new Line(centreX(from), centreY(from), centreX(to), centreY(to));
        line.setStyle("-fx-stroke: indigo;");
        line.setStrokeWidth(5);
        line.setMouseTransparent(true);
        line.getStyleClass().add(LINE_STYLE);
        nodes.add(line);
        context.root().getChildren().add(line);
    }

    private double centreX(int number) {
        StackPane shape = shapes.get(number - 1);
        return shape.getLayoutX() + shape.getPrefWidth() / 2;
    }

    private double centreY(int number) {
        StackPane shape = shapes.get(number - 1);
        return shape.getLayoutY() + shape.getPrefHeight() / 2;
    }

    private void turnRed(int number) {
        for (Node circle : shapes.get(number - 1).getChildren()) {
            ((Circle) circle).setFill(Color.RED);
        }
    }
}
