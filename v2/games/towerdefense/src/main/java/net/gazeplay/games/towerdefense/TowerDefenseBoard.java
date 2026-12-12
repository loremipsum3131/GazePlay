package net.gazeplay.games.towerdefense;

import javafx.animation.FadeTransition;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.ParallelTransition;
import javafx.animation.PauseTransition;
import javafx.animation.Timeline;
import javafx.animation.TranslateTransition;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.DoubleBinding;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Group;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Arc;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.Ellipse;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import javafx.scene.text.TextAlignment;
import javafx.util.Duration;
import net.gazeplay.games.towerdefense.logic.Battle;
import net.gazeplay.games.towerdefense.logic.Blizzard;
import net.gazeplay.games.towerdefense.logic.Enemy;
import net.gazeplay.games.towerdefense.logic.TileMap;
import net.gazeplay.games.towerdefense.logic.Tower;
import net.gazeplay.gaze.GazeEventType;
import net.gazeplay.sdk.DwellRegistration;
import net.gazeplay.sdk.DwellSpec;
import net.gazeplay.sdk.FrameLoop;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazeRegistration;

import java.util.ArrayList;
import java.util.List;

/**
 * The display and the gaze controls of v1 {@code TowerDefense}: the canvas, the top bar (lives, money, waves, "send
 * next wave" button, blizzard), the tower spots, the tower selection disc, the messages. Same nodes in the same
 * order as v1. The game loop is a {@link FrameLoop}, one {@link Battle#tick()} per frame as in v1.
 */
final class TowerDefenseBoard implements Battle.Listener {

    /** Ids of the nodes the tests look at. */
    static final String WAVE_BUTTON_ID = "td-wave-button";
    static final String BLIZZARD_ID = "td-blizzard";
    static final String BLIZZARD_GIF_ID = "td-blizzard-gif";
    static final String COOLDOWN_ID = "td-cooldown";
    static final String LIFE_ID = "td-life";
    static final String MONEY_ID = "td-money";
    static final String WAVE_ID = "td-wave";
    static final String SPOT_ID = "td-spot-";
    static final String SELECTION_ID = "td-selection";
    static final String TOWER_ICON_ID = "td-tower-";
    static final String SELL_ID = "td-sell";
    static final String MESSAGE_STYLE = "td-message";

    /** v1 {@code mainCircleRadius} of the selection disc, in tiles. */
    private static final double SELECTION_RADIUS = 2.5;
    private static final String FONT_STYLE_END = ";-fx-font-family: 'Agency FB'";
    private static final Duration FLOAT_LENGTH = Duration.millis(1500);

    private final GameContext context;
    private final TileMap map;
    private final Battle battle;
    private final Blizzard blizzard = new Blizzard();
    private final DoubleBinding tileWidth;
    private final DoubleBinding tileHeight;
    private final BattleCanvas canvas;
    private final VBox messages = new VBox();
    private final List<MessageSlot> messageSlots = new ArrayList<>();
    private final List<FloatingIcon> floatingIcons = new ArrayList<>();
    private final Image moneyGain;
    private final Image moneyLoss;
    private final DwellSpec dwell;

    private Label lifeLabel;
    private Label moneyLabel;
    private Label waveLabel;
    private Button waveButton;
    private Label blizzardLabel;
    private ProgressIndicator blizzardGauge;
    private ImageView blizzardGif;
    private Arc cooldown;
    private ProgressIndicator spotGauge;
    private FrameLoop gameLoop;
    private FrameLoop cooldownLoop;
    private PauseTransition blizzardEnd;
    private boolean blizzardAccepted;

    TowerDefenseBoard(GameContext context, TowerDefenseVariant variant) {
        this.context = context;
        this.map = variant.map();
        this.battle = new Battle(map, this);
        this.tileWidth = context.widthProperty().divide(map.columns());
        this.tileHeight = context.heightProperty().divide(map.rows());
        this.canvas = new BattleCanvas(context, battle, tileWidth, tileHeight);
        this.moneyGain = context.assets().image("images/moneyGain.png");
        this.moneyLoss = context.assets().image("images/moneyLoss.png");
        this.dwell = DwellSpec.of(context.settings().fixationLength());
    }

    void start() {
        canvas.widthProperty().bind(context.widthProperty());
        canvas.heightProperty().bind(context.heightProperty());
        context.scope().listen(canvas.widthProperty(), (observable, before, after) -> canvas.draw());
        context.scope().listen(canvas.heightProperty(), (observable, before, after) -> canvas.draw());
        context.root().getChildren().add(canvas);

        // v1 message queue.
        messages.setAlignment(Pos.CENTER);
        messages.setPadding(new Insets(160));
        context.root().getChildren().add(messages);

        HBox topBar = new HBox();
        topBar.setSpacing(30);
        topBar.setPadding(new Insets(10, 0, 0, 15));
        context.root().getChildren().add(topBar);

        lifeLabel = label(LIFE_ID, "images/heart.png");
        moneyLabel = label(MONEY_ID, "images/money.png");
        waveLabel = label(WAVE_ID, "images/wave.png");
        topBar.getChildren().addAll(lifeLabel, moneyLabel, waveLabel);
        refreshLabels();

        addWaveButton(topBar);
        addBlizzard(topBar);
        addSpots();

        gameLoop = context.scope().everyFrame(now -> frame());
    }

    /** One frame of the v1 game loop: the simulation, the labels, the drawing; it stops once the castle fell. */
    private void frame() {
        battle.tick();
        refreshLabels();
        canvas.draw();
        if (battle.isOver()) {
            gameLoop.pause();
        }
    }

    private void refreshLabels() {
        lifeLabel.setText(battle.life() + "/" + Battle.START_LIFE);
        moneyLabel.setText(String.valueOf(battle.money()));
        waveLabel.setText(String.valueOf(battle.waveCount()));
        if (waveButton != null) {
            waveButton.setVisible(battle.isWaveButtonShown());
        }
    }

    /** v1 {@code createLabel}: text in Agency FB, half a tile high, with a one-tile picture. */
    private Label label(String id, String image) {
        Label label = new Label();
        label.setId(id);
        label.styleProperty().bind(fontStyle());
        ImageView picture = new ImageView(context.assets().image(image));
        picture.fitWidthProperty().bind(tileWidth);
        picture.fitHeightProperty().bind(tileHeight);
        label.setGraphic(picture);
        return label;
    }

    private javafx.beans.binding.StringExpression fontStyle() {
        return Bindings.concat("-fx-font-size: ", tileWidth.divide(2), FONT_STYLE_END);
    }

    // Send next wave.

    private void addWaveButton(HBox topBar) {
        ProgressIndicator gauge = gauge();
        context.root().getChildren().add(gauge);

        waveButton = new Button(context.translations().text("wave.send"));
        waveButton.setId(WAVE_BUTTON_ID);
        waveButton.styleProperty().bind(fontStyle());
        topBar.getChildren().add(waveButton);

        // v1: a Timeline of FIXATION_LENGTH started at each entry (no start delay, no condition), stopped at the
        // exit; its gauge stays full once the wave is sent, until the exit.
        DwellRegistration registration = context.gaze().onDwell(waveButton, dwell, () -> {
            battle.sendWave();
            refreshLabels();
        });
        gauge.progressProperty().bind(registration.progressProperty());
        context.gaze().onGaze(waveButton, (type, x, y) -> {
            if (type == GazeEventType.ENTERED) {
                gauge.setStyle(context.settings().progressBarStyle());
                gauge.setMinSize(tileWidth.get(), tileHeight.get());
                gauge.relocate(waveButton.getLayoutX() + waveButton.getWidth() / 2 - gauge.getWidth() / 2,
                    waveButton.getLayoutY());
                gauge.setVisible(true);
            } else if (type == GazeEventType.EXITED) {
                gauge.setVisible(false);
            }
        });
    }

    // Blizzard.

    private void addBlizzard(HBox topBar) {
        blizzardLabel = label(BLIZZARD_ID, "images/blizzardIcon.png");
        ImageView icon = new ImageView(context.assets().image("images/blizzardIcon.png"));
        icon.fitWidthProperty().bind(tileWidth.multiply(1.5));
        icon.fitHeightProperty().bind(tileHeight.multiply(1.5));
        blizzardLabel.setGraphic(icon);
        topBar.getChildren().add(blizzardLabel);

        ProgressIndicator gauge = gauge();
        blizzardGauge = gauge;
        context.root().getChildren().add(gauge);

        blizzardGif = new ImageView(context.assets().image("images/blizzard.gif"));
        blizzardGif.setId(BLIZZARD_GIF_ID);
        blizzardGif.fitWidthProperty().bind(context.widthProperty());
        blizzardGif.fitHeightProperty().bind(context.heightProperty());

        cooldown = new Arc();
        cooldown.setId(COOLDOWN_ID);
        cooldown.centerXProperty().bind(blizzardLabel.layoutXProperty().add(blizzardLabel.widthProperty().divide(2)));
        cooldown.centerYProperty().bind(blizzardLabel.layoutYProperty().add(blizzardLabel.heightProperty().divide(2)));
        cooldown.radiusXProperty().bind(blizzardLabel.widthProperty().divide(2));
        cooldown.radiusYProperty().bind(blizzardLabel.heightProperty().divide(2));
        cooldown.setStartAngle(90);
        cooldown.setLength(360);
        cooldown.setType(ArcType.ROUND);
        cooldown.setOpacity(0.75);
        cooldown.setFill(Color.DARKGREY);

        cooldownLoop = context.scope().everyFrame(now -> {
            double angle = blizzard.cooldownAngle(now);
            if (angle < 0) {
                context.root().getChildren().remove(cooldown);
                cooldownLoop.pause();
            } else {
                cooldown.setLength(angle);
            }
        });
        cooldownLoop.pause();

        blizzardEnd = context.scope().animate(new PauseTransition(toFx(Blizzard.LENGTH)));
        blizzardEnd.setOnFinished(event -> {
            context.root().getChildren().remove(blizzardGif);
            battle.freezeAll(false);
        });

        // v1: the entry starts a fixation only when the blizzard is ready (30 s since the last one).
        DwellRegistration registration = context.gaze().onDwell(blizzardLabel, dwell, this::blizzardFixed);
        gauge.progressProperty().bind(registration.progressProperty());
        context.gaze().onGaze(blizzardLabel, (type, x, y) -> {
            if (type == GazeEventType.ENTERED && blizzard.isReady(System.nanoTime())) {
                blizzardAccepted = true;
                gauge.setStyle(context.settings().progressBarStyle());
                gauge.setMinSize(blizzardLabel.getWidth(), blizzardLabel.getHeight());
                gauge.relocate(blizzardLabel.getLayoutX(), blizzardLabel.getLayoutY());
                gauge.setVisible(true);
            } else if (type == GazeEventType.EXITED) {
                blizzardAccepted = false;
                gauge.setVisible(false);
            }
        });
    }

    private void blizzardFixed() {
        if (!blizzardAccepted) {
            return;
        }
        blizzardAccepted = false;
        long now = System.nanoTime();
        blizzard.trigger(now);
        blizzardGauge.setVisible(false);
        context.root().getChildren().add(blizzardGif);
        battle.freezeAll(true);
        cooldown.setLength(360);
        context.root().getChildren().remove(cooldown);
        context.root().getChildren().add(cooldown);
        cooldownLoop.resume();
        blizzardEnd.playFromStart();
    }

    // Tower spots and the selection disc.

    private void addSpots() {
        spotGauge = gauge();
        context.root().getChildren().add(spotGauge);
        for (TileMap.Tile spot : map.turrets()) {
            Rectangle rectangle = new Rectangle();
            rectangle.setId(SPOT_ID + spot.column() + "-" + spot.row());
            rectangle.xProperty().bind(tileWidth.multiply(spot.column() - 0.5));
            rectangle.yProperty().bind(tileHeight.multiply(spot.row() - 0.5));
            rectangle.widthProperty().bind(tileWidth.multiply(2));
            rectangle.heightProperty().bind(tileHeight.multiply(2));
            rectangle.setOpacity(0);

            // v1: a Timeline of FIXATION_LENGTH started at each entry, stopped at the exit; one gauge for all.
            DwellRegistration registration = context.gaze().onDwell(rectangle, dwell, () -> {
                spotGauge.setVisible(false);
                openSelection(spot.column(), spot.row());
            });
            context.gaze().onGaze(rectangle, (type, x, y) -> {
                if (type == GazeEventType.ENTERED) {
                    spotGauge.progressProperty().bind(registration.progressProperty());
                    spotGauge.setStyle(context.settings().progressBarStyle());
                    spotGauge.setMinSize(tileWidth.get(), tileHeight.get());
                    spotGauge.relocate(spot.column() * tileWidth.get(), spot.row() * tileHeight.get());
                    spotGauge.setVisible(true);
                } else if (type == GazeEventType.EXITED) {
                    spotGauge.setVisible(false);
                }
            });
            context.root().getChildren().add(rectangle);
        }
    }

    /** v1 {@code createTowerSelection}: the disc with the four towers, or the sell icon and the tower's figures. */
    private void openSelection(int column, int row) {
        Selection selection = new Selection();
        selection.group.setId(SELECTION_ID);
        context.root().getChildren().add(selection.group);
        double width = tileWidth.get();
        double height = tileHeight.get();

        Ellipse disc = new Ellipse((column + 0.5) * width, (row + 0.5) * height, SELECTION_RADIUS * width,
            SELECTION_RADIUS * height);
        disc.setFill(Color.MEDIUMSLATEBLUE);
        disc.setOpacity(0.75);
        selection.group.getChildren().add(disc);

        selection.gauge.setVisible(false);
        selection.gauge.setMouseTransparent(true);
        selection.gauge.setMinSize((SELECTION_RADIUS - 0.5) * width, (SELECTION_RADIUS - 0.5) * height);

        Tower existing = battle.towerAt(column, row);
        if (existing != null) {
            addSellIcon(selection, column, row);
            showMessage(Color.WHITE, context.translations().text("message.towerInfo",
                String.valueOf(existing.damage()), String.valueOf(existing.range()),
                String.format(context.settings().locale(), "%.2f", existing.projectileSpeed())));
        } else {
            addTowerIcon(selection, Tower.Kind.BASIC, column, row);
            addTowerIcon(selection, Tower.Kind.MISSILE, column, row);
            addTowerIcon(selection, Tower.Kind.CANON, column, row);
            addTowerIcon(selection, Tower.Kind.DOUBLE, column, row);
        }

        // v1: a larger invisible rectangle behind the disc ("to work better with eye-tracking"); leaving it closes
        // the selection.
        Rectangle area = new Rectangle((column - SELECTION_RADIUS) * width, (row - SELECTION_RADIUS) * height,
            (SELECTION_RADIUS * 2 + 1) * width, (SELECTION_RADIUS * 2 + 1) * height);
        area.setOpacity(0);
        area.setViewOrder(10);
        selection.group.getChildren().add(area);
        selection.registrations.add(context.gaze().onGaze(area, (type, x, y) -> {
            if (type == GazeEventType.EXITED) {
                closeSelection(selection);
            }
        }));
        selection.group.getChildren().add(selection.gauge);
    }

    private void addTowerIcon(Selection selection, Tower.Kind kind, int column, int row) {
        double width = tileWidth.get();
        double height = tileHeight.get();
        StackPane pane = new StackPane();
        ImageView tower = new ImageView(context.assets().image("images/" + kind.image() + ".png"));
        tower.setId(TOWER_ICON_ID + kind);
        tower.setFitWidth((SELECTION_RADIUS - 0.5) * width);
        tower.setFitHeight((SELECTION_RADIUS - 0.5) * height);
        switch (kind) {
            case MISSILE -> {
                pane.setTranslateX((column + 0.5 - SELECTION_RADIUS) * width);
                pane.setTranslateY((row + 0.5) * height - tower.getFitHeight() / 2);
            }
            case DOUBLE -> {
                pane.setTranslateX((column + 0.5) * width - tower.getFitWidth() / 2);
                pane.setTranslateY((row + 1) * height);
            }
            case CANON -> {
                pane.setTranslateX((column + 1) * width);
                pane.setTranslateY((row + 0.5) * height - tower.getFitHeight() / 2);
            }
            case BASIC -> {
                pane.setTranslateX((column + 0.5) * width - tower.getFitWidth() / 2);
                pane.setTranslateY((row + 0.5 - SELECTION_RADIUS) * height);
            }
        }
        Label cost = new Label(String.valueOf((int) kind.cost()));
        cost.setMouseTransparent(true);
        cost.setFont(Font.font("Agency FB", tower.getFitHeight() / 2));
        pane.getChildren().addAll(tower, cost);
        tower.setPickOnBounds(true);
        selection.group.getChildren().add(pane);

        armChoice(selection, tower, pane.getTranslateX(), pane.getTranslateY(), () -> build(kind, column, row));
    }

    private void addSellIcon(Selection selection, int column, int row) {
        double width = tileWidth.get();
        double height = tileHeight.get();
        ImageView sell = new ImageView(context.assets().image("images/sellTower.png"));
        sell.setId(SELL_ID);
        sell.setPickOnBounds(true);
        sell.setFitWidth((SELECTION_RADIUS - 0.5) * width);
        sell.setFitHeight((SELECTION_RADIUS - 0.5) * height);
        sell.setX((column + 0.5) * width - sell.getFitWidth() / 2);
        sell.setY((row + 0.5 - SELECTION_RADIUS) * height);
        selection.group.getChildren().add(sell);
        armChoice(selection, sell, sell.getX(), sell.getY(), () -> {
            battle.sell(column, row);
            refreshLabels();
        });
    }

    /** v1: a Timeline of FIXATION_LENGTH per entry, the shared gauge at the icon's corner; then the disc closes. */
    private void armChoice(Selection selection, ImageView icon, double gaugeX, double gaugeY, Runnable action) {
        DwellRegistration registration = context.gaze().onDwell(icon, dwell, () -> {
            action.run();
            closeSelection(selection);
        });
        selection.registrations.add(registration);
        selection.registrations.add(context.gaze().onGaze(icon, (type, x, y) -> {
            if (type == GazeEventType.ENTERED) {
                selection.gauge.progressProperty().bind(registration.progressProperty());
                selection.gauge.setStyle(context.settings().progressBarStyle());
                selection.gauge.relocate(gaugeX, gaugeY);
                selection.gauge.setVisible(true);
            } else if (type == GazeEventType.EXITED) {
                selection.gauge.setVisible(false);
            }
        }));
    }

    private void closeSelection(Selection selection) {
        if (selection.closed) {
            return;
        }
        selection.closed = true;
        selection.gauge.progressProperty().unbind();
        for (GazeRegistration registration : selection.registrations) {
            registration.close();
        }
        selection.group.getChildren().clear();
        context.root().getChildren().remove(selection.group);
    }

    /** v1 {@code createTower}: paid, a coin falls from the spot, the build sound; or "Pas assez d'argent". */
    private void build(Tower.Kind kind, int column, int row) {
        if (battle.build(kind, column, row) == Battle.BuildResult.BUILT) {
            refreshLabels();
            double width = tileWidth.get();
            double height = tileHeight.get();
            floatIcon(moneyLoss, column * width, row * height, row * height + height / 2);
            context.audio().play("sounds/" + kind.buildSound() + ".mp3");
        } else {
            showMessage(Color.RED, context.translations().text("message.notEnoughMoney"));
        }
    }

    // Battle events.

    @Override
    public void enemyKilled(Enemy enemy) {
        double width = tileWidth.get();
        double height = tileHeight.get();
        floatIcon(moneyGain, enemy.x() * width, enemy.centerY() * height, enemy.y() * height);
    }

    @Override
    public void towerFired(Tower tower) {
        context.audio().play("sounds/" + Tower.FIRE_SOUND + ".mp3");
    }

    @Override
    public void lost() {
        // v1: the win transition (sic), then nothing: the game stays as it is until the player leaves.
        if (waveButton != null) {
            waveButton.setVisible(false);
        }
        context.celebrate(() -> {
        });
    }

    // Short animations and messages, from pools so that the scope does not grow during the game.

    /** v1 money gain / loss: half a tile, fading out in 1.5 s while moving vertically. */
    private void floatIcon(Image image, double x, double fromY, double toY) {
        FloatingIcon icon = null;
        for (FloatingIcon candidate : floatingIcons) {
            if (!candidate.busy) {
                icon = candidate;
                break;
            }
        }
        if (icon == null) {
            icon = new FloatingIcon();
            floatingIcons.add(icon);
        }
        icon.play(image, x, fromY, toY);
    }

    private final class FloatingIcon {
        private final ImageView view = new ImageView();
        private final FadeTransition fade = new FadeTransition(FLOAT_LENGTH, view);
        private final TranslateTransition move = new TranslateTransition(FLOAT_LENGTH, view);
        private final ParallelTransition both = context.scope().animate(new ParallelTransition(fade, move));
        private boolean busy;

        FloatingIcon() {
            // v1 left the faded pictures in the scene, where they caught the mouse; here they never do.
            view.setMouseTransparent(true);
            fade.setFromValue(1);
            fade.setToValue(0);
            both.setOnFinished(event -> {
                busy = false;
                context.root().getChildren().remove(view);
            });
        }

        void play(Image image, double x, double fromY, double toY) {
            busy = true;
            view.setImage(image);
            view.setFitWidth(tileWidth.get() / 2);
            view.setFitHeight(tileHeight.get() / 2);
            view.setTranslateX(x);
            view.setTranslateY(fromY);
            move.setFromY(fromY);
            move.setToY(toY);
            context.root().getChildren().remove(view);
            context.root().getChildren().add(view);
            both.playFromStart();
        }
    }

    /** v1 {@code showMessage}: a line in the message queue, shown for about 4 s. */
    private void showMessage(Color colour, String message) {
        MessageSlot slot = null;
        for (MessageSlot candidate : messageSlots) {
            if (!candidate.busy) {
                slot = candidate;
                break;
            }
        }
        if (slot == null) {
            slot = new MessageSlot();
            messageSlots.add(slot);
        }
        slot.show(colour, message);
    }

    private final class MessageSlot {
        private final Text text = new Text(130, 150, "");
        private final Timeline timeline = context.scope().animate(new Timeline(
            new KeyFrame(Duration.seconds(0.3), new KeyValue(text.opacityProperty(), 1)),
            new KeyFrame(Duration.seconds(4), new KeyValue(text.opacityProperty(), 1)),
            new KeyFrame(Duration.seconds(4.3), new KeyValue(text.opacityProperty(), 0))));
        private boolean busy;

        MessageSlot() {
            text.getStyleClass().add(MESSAGE_STYLE);
            text.setTextAlignment(TextAlignment.CENTER);
            text.setFont(new Font(context.heightProperty().get() / 10));
            text.setStyle("-fx-stroke: black; -fx-stroke-width: 3;");
            text.setWrappingWidth(context.widthProperty().get());
            timeline.setOnFinished(event -> {
                busy = false;
                messages.getChildren().remove(text);
            });
        }

        void show(Color colour, String message) {
            busy = true;
            text.setText(message);
            text.setFill(colour);
            text.setOpacity(0);
            messages.getChildren().add(text);
            timeline.playFromStart();
        }
    }

    /** One opening of the selection disc: its nodes and gaze registrations, released when it closes. */
    private static final class Selection {
        private final Group group = new Group();
        private final ProgressIndicator gauge = new ProgressIndicator(0);
        private final List<GazeRegistration> registrations = new ArrayList<>();
        private boolean closed;
    }

    private static ProgressIndicator gauge() {
        ProgressIndicator gauge = new ProgressIndicator(0);
        gauge.setMouseTransparent(true);
        gauge.setVisible(false);
        return gauge;
    }

    private static Duration toFx(java.time.Duration duration) {
        return Duration.millis((double) duration.toMillis());
    }
}
