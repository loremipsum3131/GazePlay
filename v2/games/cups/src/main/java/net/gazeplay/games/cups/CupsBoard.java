package net.gazeplay.games.cups;

import javafx.animation.PauseTransition;
import javafx.animation.TranslateTransition;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.collections.ObservableList;
import javafx.scene.Node;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.util.Duration;
import net.gazeplay.games.cups.logic.CupGrid;
import net.gazeplay.games.cups.logic.CupLayout;
import net.gazeplay.games.cups.logic.Move;
import net.gazeplay.games.cups.logic.Round;
import net.gazeplay.games.cups.logic.Shuffle;
import net.gazeplay.sdk.DwellRegistration;
import net.gazeplay.sdk.DwellSpec;
import net.gazeplay.sdk.GameContext;

import java.util.List;

/**
 * The cups, the ball and the gauges (v1 {@code CupsAndBalls}, {@code Cup}, {@code Ball}). The nodes, gaze
 * registrations and animations are created once and reused by every round (v1 rebuilt them at each round, with
 * the same look). The cups are disabled, so they ignore the gaze, from the start of a round until the pause that
 * follows the shuffle has ended.
 */
final class CupsBoard {

    /** Style class of the cups (the gaze targets); their ids are {@code cup-<index>}. */
    static final String CUP_STYLE = "cup";
    /** Style class of the ball. */
    static final String BALL_STYLE = "cup-ball";
    /** Style class of the gauges; their ids are {@code cup-gauge-<index>}. */
    static final String GAUGE_STYLE = "cup-gauge";
    /** v1 colour of the gauge: {@code PROGRESS_BAR_COLOR} default (not among the v2 settings). */
    private static final String GAUGE_COLOR = " -fx-progress-color: YELLOW";
    /** v1 minimum size of the gauge: {@code PROGRESS_BAR_SIZE} default (100) / 100. */
    private static final double GAUGE_MIN_SIZE = 1;

    private final GameContext context;
    private final int count;
    private final ImageView[] cups;
    private final ProgressIndicator[] gauges;
    private final BooleanProperty[] accepting;
    /** One per cup: the first show, and the opening of the cup. */
    private final TranslateTransition[] lifts;
    private final Circle ball = new Circle(CupLayout.BALL_RADIUS, Color.RED);
    /** The moves of the shuffle, one cup at a time. */
    private final TranslateTransition move;
    /** v1 {@code onGameStarted(2000)}. */
    private final PauseTransition settle;

    private CupLayout layout;
    private Round round;
    private CupGrid grid;
    private List<Move> moves = List.of();
    private int nextMove;

    CupsBoard(GameContext context, int count) {
        this.context = context;
        this.count = count;
        this.cups = new ImageView[count];
        this.gauges = new ProgressIndicator[count];
        this.accepting = new BooleanProperty[count];
        this.lifts = new TranslateTransition[count];
        this.move = context.scope().animate(new TranslateTransition());
        this.settle = context.scope().animate(new PauseTransition(Duration.millis(Round.SETTLE_MILLIS)));
    }

    void start() {
        Image picture = context.assets().image("images/cup.png");
        ball.getStyleClass().add(BALL_STYLE);
        // v1 order: for each cup its gauge, then (for the cup hiding the ball) the ball, then the cup, and the
        // gauge comes to the front: cup 0, gauge 0, cup 1, gauge 1...; the ball just under its cup.
        for (int index = 0; index < count; index++) {
            int cup = index;
            ImageView view = new ImageView(picture);
            view.getStyleClass().add(CUP_STYLE);
            view.setId(CUP_STYLE + "-" + cup);
            view.setDisable(true);
            cups[cup] = view;

            ProgressIndicator gauge = new ProgressIndicator(0);
            gauge.setMinSize(GAUGE_MIN_SIZE, GAUGE_MIN_SIZE);
            gauge.setStyle(GAUGE_COLOR);
            // v1 also listened on the gauge, over the cup; here it lets the gaze through to the cup below.
            gauge.setMouseTransparent(true);
            gauge.getStyleClass().add(GAUGE_STYLE);
            gauge.setId(GAUGE_STYLE + "-" + cup);
            gauges[cup] = gauge;
            accepting[cup] = new SimpleBooleanProperty(false);

            context.root().getChildren().addAll(view, gauge);

            // v1 Cup: a Timeline of FIXATION_LENGTH started at each entry (no start delay), stopped at the exit;
            // the cup is then open and ignores the gaze.
            DwellRegistration dwell = context.gaze().onDwell(view,
                DwellSpec.of(context.settings().fixationLength()), () -> chosen(cup));
            gauge.progressProperty().bind(dwell.progressProperty());
            // v1: shown from the entry while the cup can be chosen, hidden at the exit and once chosen.
            gauge.visibleProperty().bind(dwell.progressProperty().greaterThan(0).and(accepting[cup]));

            lifts[cup] = context.scope().animate(new TranslateTransition(Duration.millis(Round.OPEN_MILLIS), view));
        }
        move.setOnFinished(event -> moveFinished());
        settle.setOnFinished(event -> settled());
        newRound();
    }

    /** v1 {@code launch}: the cups back on the middle row, the ball shown under its cup, then the shuffle. */
    private void newRound() {
        move.stop();
        settle.stop();
        // v1 order of the draws: the cup hiding the ball, then the shuffle.
        round = Round.deal(count, context.random());
        grid = new CupGrid(count);
        layout = new CupLayout(context.widthProperty().get(), context.heightProperty().get(), count);
        int row = grid.row(0);
        for (int cup = 0; cup < count; cup++) {
            lifts[cup].stop();
            ImageView view = cups[cup];
            view.setTranslateX(0);
            view.setTranslateY(0);
            view.setFitWidth(layout.cupWidth());
            view.setFitHeight(layout.cupHeight());
            view.setX(layout.x(cup));
            view.setY(layout.y(row));
            view.setDisable(true);
            accepting[cup].set(false);
            placeGauge(cup, layout.x(cup), layout.y(row));
        }
        ObservableList<Node> children = context.root().getChildren();
        children.remove(ball);
        children.add(children.indexOf(cups[round.ballCup()]), ball);
        placeBall(layout.x(round.ballCup()), layout.y(row));
        ball.setVisible(true);

        moves = Shuffle.plan(count, Shuffle.EXCHANGES, context.random());
        nextMove = 0;

        // v1: the cup hiding the ball rises and comes down (1 s each way, whatever the animation speed).
        TranslateTransition show = lifts[round.ballCup()];
        show.setByY(-CupLayout.LIFT);
        show.setAutoReverse(true);
        show.setCycleCount(2);
        show.setOnFinished(event -> shown());
        show.playFromStart();
    }

    private void shown() {
        ball.setVisible(false);
        round.shown();
        playMove();
    }

    /** v1 {@code createNewTransition}: the gauge and the ball jump to the target cell, the cup slides there. */
    private void playMove() {
        Move next = moves.get(nextMove);
        int cup = grid.apply(next);
        int fromX = layout.x(next.fromX());
        int fromY = layout.y(next.fromY());
        int toX = layout.x(next.toX());
        int toY = layout.y(next.toY());
        placeGauge(cup, toX, toY);
        gauges[cup].toFront();
        if (cup == round.ballCup()) {
            placeBall(toX, toY);
        }
        move.setNode(cups[cup]);
        move.setDuration(Duration.millis(Round.MOVE_MILLIS));
        move.setByX(toX - fromX);
        move.setByY(toY - fromY);
        // v1: rate bound to the animation speed ratio.
        move.setRate(context.settings().animationSpeedRatio());
        move.playFromStart();
    }

    private void moveFinished() {
        nextMove++;
        if (nextMove < moves.size()) {
            playMove();
        } else {
            round.shuffled();
            settle.playFromStart();
        }
    }

    private void settled() {
        round.settled();
        for (int cup = 0; cup < count; cup++) {
            cups[cup].setDisable(false);
            accepting[cup].set(true);
        }
    }

    private void chosen(int cup) {
        switch (round.choose(cup)) {
            case RIGHT -> {
                context.stats().goalReached();
                for (int other = 0; other < count; other++) {
                    accepting[other].set(false);
                    cups[other].setDisable(true);
                }
                // v1 onCorrectCupSelected: the empty cups open, then the ball appears as its cup opens; the win
                // transition follows, then a new round.
                for (int empty : round.openedByWin()) {
                    open(empty, null);
                }
                ball.setVisible(true);
                open(cup, () -> context.celebrate(this::newRound));
            }
            case WRONG -> {
                accepting[cup].set(false);
                cups[cup].setDisable(true);
                open(cup, null);
            }
            case IGNORED -> {
                // Open cup, or not a time to choose: v1 ignored the gaze.
            }
        }
    }

    /** v1: the cup rises by {@link CupLayout#LIFT} in 1 s (whatever the animation speed) and stays open. */
    private void open(int cup, Runnable then) {
        TranslateTransition lift = lifts[cup];
        lift.stop();
        lift.setByY(-CupLayout.LIFT);
        lift.setAutoReverse(false);
        lift.setCycleCount(1);
        lift.setOnFinished(then == null ? null : event -> then.run());
        lift.playFromStart();
    }

    /** v1 {@code createProgressIndicator}: the gauge centred on a cup whose corner is ({@code x}, {@code y}). */
    private void placeGauge(int cup, double x, double y) {
        double width = layout.cupWidth() * CupLayout.GAUGE_RATIO;
        double height = layout.cupHeight() * CupLayout.GAUGE_RATIO;
        ProgressIndicator gauge = gauges[cup];
        gauge.setPrefSize(width, height);
        gauge.setTranslateX(x + (layout.cupWidth() - width) / 2);
        gauge.setTranslateY(y + (layout.cupHeight() - height) / 2);
    }

    private void placeBall(double cupX, double cupY) {
        ball.setCenterX(layout.ballX(cupX));
        ball.setCenterY(layout.ballY(cupY));
    }
}
