package net.gazeplay.games.cakes;

import javafx.animation.Animation;
import javafx.animation.FadeTransition;
import javafx.animation.ParallelTransition;
import javafx.animation.SequentialTransition;
import javafx.animation.TranslateTransition;
import javafx.geometry.Point2D;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.effect.ColorAdjust;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.paint.ImagePattern;
import javafx.scene.shape.Polygon;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;
import net.gazeplay.games.cakes.logic.CakeRules;
import net.gazeplay.gaze.GazeEventType;
import net.gazeplay.sdk.BackgroundStyle;
import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;
import net.gazeplay.sdk.GazeRegistration;
import net.gazeplay.sdk.ProgressButton;

import java.util.ArrayList;
import java.util.List;

/**
 * Cake factory (v1 {@code cakes.CakeFactory} and {@code ScreenCake}): the player builds a cake like the model shown
 * on the right, choosing with gauge buttons the base (sprayed by two airbrushes), the icing, the sweets and the
 * decoration of each floor. A finished cake plays the win transition, then a new model is shown. Gameplay identical
 * to v1.
 */
@GazePlayGame(id = "cakes", legacyName = "Cakes", category = {GameCategory.SELECTION, GameCategory.MEMORIZATION},
    variants = CakeVariant.class)
public final class CakesGame implements Game<CakeVariant> {

    static final String BUTTON_STYLE = "cakes-button";
    static final String CAKE_STYLE = "cakes-cake";
    static final String MODEL_STYLE = "cakes-model";

    /** v1 sizes of the pages: menu, bases, icings, sweets, decorations (with the return button), unused page. */
    private static final int PAGES = 6;
    private static final int[] PAGE_BUTTONS = {0, 5, 6, 4, 3};
    private static final Color[] COLOURS = {Color.LIGHTPINK, Color.LIGHTYELLOW, Color.LIGHTGREEN, Color.LIGHTBLUE,
        Color.LIGHTCORAL};
    private static final Color[] SPRAY_COLOURS = {Color.rgb(232, 193, 136), Color.rgb(255, 114, 113),
        Color.rgb(113, 171, 255), Color.rgb(128, 70, 50)};
    /** v1 {@code onGameStarted(2000)}: the game area ignores the mouse for 2 s (not the eye tracker). */
    private static final java.time.Duration START_DELAY = java.time.Duration.ofSeconds(2);
    /** v1 {@code playWinTransition(500, ...)}. */
    private static final java.time.Duration WIN_DELAY = java.time.Duration.ofMillis(500);

    private GameContext context;
    private CakeVariant variant;
    private CakeRules rules;
    private double width;
    private double height;
    private double centerX;
    private double centerY;
    private double buttonSize;

    /** v1 {@code this}: the background and the pages of buttons, under everything else. */
    private final Group factory = new Group();
    private Rectangle background;
    private Node backgroundPicture;
    private final List<List<ProgressButton>> pages = new ArrayList<>();
    private final ProgressButton[] menu = new ProgressButton[4];
    private final StackPane[] cakes = new StackPane[CakeRules.FLOORS];
    private int currentCake;
    private int maxCake;
    private boolean icing;

    private Pane model;
    private final List<GazeRegistration> modelGaze = new ArrayList<>();
    private FadeTransition modelFadeOut;
    private FadeTransition modelVanish;
    private FadeTransition modelReveal;
    /** v1 {@code ft}, kept between rounds: null until the gaze first left the hidden model. */
    private boolean vanishedOnce;

    private final List<Grab> grabs = new ArrayList<>();
    private final List<Spray> sprays = new ArrayList<>();

    @Override
    public void start(GameContext gameContext, CakeVariant cakeVariant) {
        this.context = gameContext;
        this.variant = cakeVariant;
        this.rules = new CakeRules(variant == CakeVariant.ONELAYER);
        width = context.widthProperty().get();
        height = context.heightProperty().get();
        resetSizes();
        initBackground();
        modelFadeOut = context.scope().animate(new FadeTransition(Duration.millis(5000)));
        modelFadeOut.setDelay(Duration.millis(5000));
        modelFadeOut.setToValue(0);
        modelVanish = context.scope().animate(new FadeTransition(Duration.millis(500)));
        modelVanish.setDelay(Duration.millis(500));
        modelVanish.setFromValue(1);
        modelVanish.setToValue(0);
        modelReveal = context.scope().animate(new FadeTransition(Duration.millis(500)));
        modelReveal.setToValue(1);
        // v1 dispose() counted the layers like the model, also when the game was left.
        context.scope().onClose(this::countGoodAnswers);
        launch();
    }

    private void resetSizes() {
        centerX = width / 2;
        centerY = height / 2;
        buttonSize = width / 8;
        currentCake = 0;
        maxCake = 0;
        icing = false;
    }

    private void initBackground() {
        if (!context.settings().backgroundEnabled()) {
            return;
        }
        background = new Rectangle(0, 0, width, height);
        updateBackgroundColour(COLOURS[0]);
        Rectangle picture = new Rectangle(0, 0, width, height);
        picture.setFill(new ImagePattern(context.assets().image("images/background.png")));
        picture.setMouseTransparent(true);
        if (context.settings().backgroundStyle() == BackgroundStyle.LIGHT) {
            ColorAdjust lighter = new ColorAdjust();
            lighter.setBrightness(0.5);
            picture.setEffect(lighter);
        }
        backgroundPicture = picture;
    }

    private void updateBackgroundColour(Color colour) {
        if (background != null) {
            background.setFill(colour);
            if (context.settings().backgroundStyle() == BackgroundStyle.LIGHT) {
                background.setOpacity(0.5);
            }
        }
    }

    /** v1 {@code launch}: a new cake and a new model; the mouse is ignored for 2 s. */
    private void launch() {
        for (List<ProgressButton> page : pages) {
            page.forEach(ProgressButton::disarm);
        }
        modelGaze.forEach(GazeRegistration::close);
        modelGaze.clear();
        context.root().getChildren().clear();
        factory.getChildren().clear();
        if (background != null) {
            factory.getChildren().addAll(background, backgroundPicture);
        }
        context.root().getChildren().add(factory);

        rules.clearLayers();
        for (int floor = 0; floor < CakeRules.FLOORS; floor++) {
            cakes[floor] = new StackPane();
        }
        createCake(0);
        createPages();
        active(0);
        createModel();
        winButton(false);

        context.root().setDisable(true);
        context.scope().after(START_DELAY, () -> context.root().setDisable(false));
    }

    // ---------------------------------------------------------------- pages of buttons

    private void createPages() {
        pages.clear();
        for (int page = 0; page < PAGES; page++) {
            pages.add(new ArrayList<>());
        }
        for (int i = 0; i < menu.length; i++) {
            int opened = i + 1;
            ProgressButton button = button("images/menu" + i + ".png");
            button.node().setLayoutX((i + 1) * width / 5 - buttonSize / 2);
            button.arm(() -> openPage(opened));
            menu[i] = button;
            pages.get(0).add(button);
        }
        for (int page = 1; page <= 4; page++) {
            int count = PAGE_BUTTONS[page];
            for (int i = 0; i < count - 1; i++) {
                int choice = i;
                int layer = page;
                ProgressButton button = button("images/" + (page - 1) + (i + 1) + ".png");
                button.node().setLayoutX((i + 1) * width / count - buttonSize / 2);
                button.arm(() -> chosen(choice, layer));
                pages.get(page).add(button);
            }
            ProgressButton back = button("images/return.png");
            back.node().setLayoutX(width - buttonSize);
            back.node().setLayoutY(height - 1.2 * buttonSize);
            back.arm(this::backToScreenZero);
            pages.get(page).add(back);
        }
        for (int page = PAGES - 1; page >= 0; page--) {
            for (ProgressButton button : pages.get(page)) {
                factory.getChildren().add(button.node());
            }
        }
    }

    /** v1 gauge button: a light grey disc of half the button size, the picture 2/3 of it wide. */
    private ProgressButton button(String picture) {
        ImageView view = new ImageView(context.assets().image(picture));
        view.setFitWidth(2 * buttonSize / 3);
        view.setPreserveRatio(true);
        ProgressButton button = new ProgressButton(context, view);
        button.disc().setRadius(buttonSize / 2);
        button.node().getStyleClass().add(BUTTON_STYLE);
        button.node().setId(BUTTON_STYLE + "-" + picture.substring(picture.lastIndexOf('/') + 1,
            picture.lastIndexOf('.')));
        return button;
    }

    /** v1 {@code ProgressButton.active()}. */
    private static void activate(ProgressButton button) {
        button.node().setOpacity(1);
        button.gauge().setOpacity(0);
        button.node().setDisable(false);
    }

    /** v1 {@code ProgressButton.disable()}. */
    private static void deactivate(ProgressButton button) {
        button.node().setOpacity(0);
        button.node().setDisable(true);
    }

    /** v1 {@code active}: only the buttons of {@code page} are shown (-1: none). */
    private void active(int page) {
        for (int other = 0; other < PAGES; other++) {
            for (ProgressButton button : pages.get(other)) {
                if (other == page) {
                    activate(button);
                } else {
                    deactivate(button);
                }
            }
        }
    }

    /** v1 menu button: its page comes to the front, then the cakes. */
    private void openPage(int page) {
        for (ProgressButton button : pages.get(page)) {
            button.node().toFront();
        }
        for (int floor = 0; floor <= maxCake; floor++) {
            cakes[floor].toFront();
        }
        active(page);
        updateBackgroundColour(COLOURS[page]);
    }

    private void backToScreenZero() {
        for (int floor = 0; floor <= maxCake; floor++) {
            cakes[floor].toFront();
        }
        active(0);
        winButton(false);
        for (ProgressButton button : pages.get(0)) {
            button.node().toFront();
        }
        updateBackgroundColour(COLOURS[0]);
    }

    /** v1 selection button: a layer of the current floor. */
    private void chosen(int choice, int page) {
        if (page == 2) {
            icing = true;
        }
        // v1 failed (and did nothing more) while the floor was still being brought by the grab.
        if (execAnim(choice, page)) {
            winButton(true);
        }
    }

    private boolean execAnim(int choice, int page) {
        StackPane cake = cakes[currentCake];
        if (cake.getChildren().size() < page) {
            return false;
        }
        if (page == 1) {
            spray(choice, cake);
        } else {
            cake.getChildren().set(page - 1, layerView(page - 1, choice + 1, currentCake));
        }
        rules.set(currentCake, page - 1, choice + 1);
        return true;
    }

    private ImageView layerView(int layer, int value, int floor) {
        ImageView view = new ImageView(context.assets().image("images/" + layer + value + ".png"));
        view.setFitWidth(width / (4 + floor));
        view.setPreserveRatio(true);
        return view;
    }

    /** v1 {@code winButton}. */
    private void winButton(boolean winOnly) {
        CakeRules.Check check = rules.check(currentCake);
        if (!winOnly) {
            if (icing) {
                activate(menu[2]);
            } else {
                deactivate(menu[2]);
                menu[2].node().setOpacity(0.5);
            }
        }
        if (winOnly && check.currentOk() && variant != CakeVariant.ONELAYER && maxCake < 2) {
            backToScreenZero();
            maxCake++;
            currentCake = maxCake;
            createCake(maxCake);
            deactivate(menu[2]);
            menu[2].node().setOpacity(0.5);
        }
        if (check.win()) {
            win();
        }
    }

    /** v1 {@code winFunction}: the model shows again, then the win transition and a new cake. */
    private void win() {
        active(-1);
        modelReveal.stop();
        modelReveal.setNode(model);
        modelReveal.setOnFinished(event -> context.celebrate(WIN_DELAY, () -> {
            countGoodAnswers();
            resetSizes();
            launch();
        }));
        modelReveal.playFromStart();
    }

    private void countGoodAnswers() {
        for (int i = rules.goodAnswers(); i > 0; i--) {
            context.stats().goalReached();
        }
    }

    // ---------------------------------------------------------------- model

    /** v1 {@code generateRandomCake}: the model, half size, on the right. */
    private void createModel() {
        rules.newModel(context.random());
        model = new Pane();
        model.getStyleClass().add(MODEL_STYLE);
        double originY = 0;
        int floors = variant == CakeVariant.ONELAYER ? 1 : CakeRules.FLOORS;
        int decorations = variant == CakeVariant.ONELAYER ? 4 : 3;
        for (int floor = 0; floor < floors; floor++) {
            if (floor == 2) {
                decorations = 4;
            }
            for (int layer = 0; layer < decorations; layer++) {
                Image image = context.assets().image("images/" + layer + rules.model(floor, layer) + ".png");
                ImageView view = new ImageView(image);
                double fit = width / (2 * (4 + floor));
                view.setFitWidth(fit);
                view.setPreserveRatio(true);
                double layerHeight = image.getHeight() * fit / image.getWidth();
                if (floor != 0 && layer == 0) {
                    originY -= layerHeight / 2;
                }
                model.getChildren().add(view);
                view.setLayoutX(-fit / 2);
                view.setLayoutY(originY);
            }
        }
        model.setLayoutX(3 * width / 4);
        model.setLayoutY(height / 2);
        context.root().getChildren().add(model);
        if (variant == CakeVariant.THREELAYERSHIDEN) {
            // v1 listened to the mouse only; here the gaze (eye tracker and mouse) shows the model again.
            modelGaze.add(context.gaze().onGaze(model, (type, x, y) -> {
                if (type == GazeEventType.ENTERED && vanishedOnce) {
                    modelVanish.stop();
                    model.setOpacity(1);
                } else if (type == GazeEventType.EXITED) {
                    vanishedOnce = true;
                    modelVanish.stop();
                    modelVanish.setNode(model);
                    modelVanish.playFromStart();
                }
            }));
            modelFadeOut.stop();
            modelFadeOut.setNode(model);
            modelFadeOut.playFromStart();
        }
    }

    // ---------------------------------------------------------------- the grab brings a floor

    /** v1 {@code createCake}: the grab brings floor {@code floor} (base 1) to the middle. */
    private void createCake(int floor) {
        rules.set(floor, 0, 1);
        icing = false;
        if (floor != 0) {
            cakes[floor - 1].getChildren().set(3, new ImageView());
        }
        Grab grab = idle(grabs, Grab::running, Grab::new);
        double fit = width / (4 + floor);
        Image base = context.assets().image("images/01.png");
        Image hand = context.assets().image("images/grab.png");
        double handHeight = hand.getHeight() * fit / hand.getWidth();
        double cakeHeight = base.getHeight() * fit / base.getWidth();
        if (floor != 0) {
            centerY -= cakeHeight / 2;
        }
        grab.bring(floor, fit, cakeHeight, handHeight, base, hand);
        context.audio().play("sounds/grabcoming.mp3");
    }

    /** v1: the grab and the floor it carries (a new pane each time in v1; reused here). */
    private final class Grab {
        private final Pane pane = new Pane();
        private final ImageView carried = new ImageView();
        private final ImageView hand = new ImageView();
        private final TranslateTransition across = new TranslateTransition(Duration.millis(1500), pane);
        private final TranslateTransition down = new TranslateTransition(Duration.millis(1000), pane);
        private final SequentialTransition coming = context.scope().animate(new SequentialTransition(across, down));
        private final TranslateTransition up = new TranslateTransition(Duration.millis(500), pane);
        private final TranslateTransition away = new TranslateTransition(Duration.millis(500), pane);
        private final SequentialTransition leaving = context.scope().animate(new SequentialTransition(up, away));

        Grab() {
            carried.setPreserveRatio(true);
            hand.setPreserveRatio(true);
        }

        boolean running() {
            return coming.getStatus() == Animation.Status.RUNNING || leaving.getStatus() == Animation.Status.RUNNING;
        }

        void bring(int floor, double fit, double cakeHeight, double handHeight, Image base, Image handImage) {
            carried.setImage(base);
            carried.setFitWidth(fit);
            hand.setImage(handImage);
            hand.setFitWidth(fit);
            hand.setY(cakeHeight - handHeight);
            pane.getChildren().setAll(carried, hand);
            pane.setTranslateX(0);
            pane.setTranslateY(0);
            pane.setLayoutX(-fit);
            context.root().getChildren().remove(pane);
            context.root().getChildren().add(pane);
            across.setToX(centerX - fit / 2 + fit);
            down.setToY(centerY);
            double y = centerY;
            coming.setOnFinished(event -> {
                pane.getChildren().remove(carried);
                StackPane cake = new StackPane();
                cake.getChildren().addAll(layerView(0, 1, floor), new ImageView(), new ImageView(), new ImageView());
                cake.setLayoutX(centerX - fit / 2);
                cake.setLayoutY(y);
                cake.getStyleClass().add(CAKE_STYLE);
                cakes[floor] = cake;
                context.root().getChildren().add(cake);
                pane.toFront();
                up.setToY(-cakeHeight);
                away.setToX(-fit);
                leaving.playFromStart();
            });
            coming.playFromStart();
        }
    }

    // ---------------------------------------------------------------- the airbrushes spray a base

    private void spray(int choice, StackPane cake) {
        Spray spray = idle(sprays, Spray::running, Spray::new);
        spray.play(choice, cake);
        context.audio().play("sounds/spray.mp3");
    }

    /** v1 {@code aerographAnimation}: two airbrushes come from the sides and spray the new base colour. */
    private final class Spray {
        private final ImageView left = new ImageView();
        private final ImageView right = new ImageView();
        private final Polygon leftJet = new Polygon();
        private final Polygon rightJet = new Polygon();
        private final TranslateTransition leftIn = new TranslateTransition(Duration.millis(500), left);
        private final TranslateTransition rightIn = new TranslateTransition(Duration.millis(500), right);
        private final FadeTransition leftFade = new FadeTransition(Duration.seconds(2.5), leftJet);
        private final FadeTransition rightFade = new FadeTransition(Duration.seconds(2.5), rightJet);
        private final FadeTransition oldBaseFade = new FadeTransition(Duration.seconds(1.5));
        private final SequentialTransition spraying = context.scope().animate(new SequentialTransition(
            new ParallelTransition(leftIn, rightIn), new ParallelTransition(leftFade, rightFade, oldBaseFade)));
        private final TranslateTransition leftOut = new TranslateTransition(Duration.millis(500), left);
        private final TranslateTransition rightOut = new TranslateTransition(Duration.millis(500), right);
        private final ParallelTransition leaving = context.scope().animate(new ParallelTransition(leftOut, rightOut));

        Spray() {
            Image airbrush = context.assets().image("images/aero.png");
            for (ImageView view : new ImageView[] {left, right}) {
                view.setImage(airbrush);
                view.setFitWidth(width / 2.5);
                view.setPreserveRatio(true);
            }
            right.setScaleX(-1);
            leftIn.setToX(width / 2.5);
            rightIn.setToX(-width / 2.5);
            leftFade.setToValue(0.5);
            rightFade.setToValue(0.5);
            oldBaseFade.setToValue(0);
            leftOut.setToX(0);
            rightOut.setToX(0);
        }

        boolean running() {
            return spraying.getStatus() == Animation.Status.RUNNING
                || leaving.getStatus() == Animation.Status.RUNNING;
        }

        void play(int choice, StackPane cake) {
            ImageView oldBase = (ImageView) cake.getChildren().getFirst();
            double cakeHeight = oldBase.getImage().getHeight() * oldBase.getFitWidth() / oldBase.getImage().getWidth();
            double cakeWidth = oldBase.getFitWidth();
            double top = cake.localToParent(oldBase.localToParent(0, 0)).getY();
            double bottom = top + 7 * cakeHeight / 8;
            top = top + 1.9 * cakeHeight / 8;

            double offset = width / 2.5;
            Image airbrush = left.getImage();
            double airbrushHeight = airbrush.getHeight() * offset / airbrush.getWidth();
            left.setTranslateX(0);
            right.setTranslateX(0);
            left.setLayoutX(-offset);
            right.setLayoutX(width);
            left.setLayoutY(height / (3 * (currentCake + 1)));
            right.setLayoutY(height / (3 * (currentCake + 1)));
            Point2D nozzle = left.localToParent(0, 0);
            double nozzleY = 9 * airbrushHeight / 11 + nozzle.getY();
            leftJet.getPoints().setAll(offset, nozzleY, width / 2 + cakeWidth / 4, top,
                width / 2 + cakeWidth / 3, bottom, width / 2 - cakeWidth / 3, bottom);
            rightJet.getPoints().setAll(width - offset, nozzleY, width / 2 - cakeWidth / 4, top,
                width / 2 - cakeWidth / 3, bottom, width / 2 + cakeWidth / 3, bottom);
            for (Polygon jet : new Polygon[] {leftJet, rightJet}) {
                jet.setOpacity(0);
                jet.setFill(SPRAY_COLOURS[choice]);
            }
            context.root().getChildren().removeAll(left, right, leftJet, rightJet);
            context.root().getChildren().addAll(left, right, leftJet, rightJet);

            // The new base under the old one, which fades out.
            cake.getChildren().set(0, layerView(0, choice + 1, currentCake));
            cake.getChildren().add(1, oldBase);
            oldBaseFade.setNode(oldBase);
            spraying.setOnFinished(event -> {
                leaving.playFromStart();
                cake.getChildren().remove(oldBase);
                context.root().getChildren().removeAll(leftJet, rightJet);
            });
            spraying.playFromStart();
        }
    }

    private static <T> T idle(List<T> pool, java.util.function.Predicate<T> busy,
                              java.util.function.Supplier<T> create) {
        for (T item : pool) {
            if (!busy.test(item)) {
                return item;
            }
        }
        T item = create.get();
        pool.add(item);
        return item;
    }
}
