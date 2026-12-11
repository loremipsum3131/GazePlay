package net.gazeplay.games.flowerofnumbers;

import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.collections.ObservableList;
import javafx.scene.Node;
import javafx.scene.image.Image;
import javafx.scene.paint.ImagePattern;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;
import net.gazeplay.games.flowerofnumbers.logic.Flower;
import net.gazeplay.games.flowerofnumbers.logic.FlowerLayout;
import net.gazeplay.games.flowerofnumbers.logic.FlowerLayout.Point;
import net.gazeplay.games.flowerofnumbers.logic.FlowerLayout.Source;
import net.gazeplay.games.flowerofnumbers.logic.Petal;
import net.gazeplay.games.flowerofnumbers.logic.PistilDraw;
import net.gazeplay.sdk.GameContext;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

/**
 * The v1 screen ({@code FlowerOfNumbersGame}): the flower fills the height of the area, the pistil shows the
 * number to make, the number objects (digits, words, fingers, dice, money) stand around it. Looking at an object
 * (v1 {@code ProgressButton}: 300 ms, then the fixation length) sends a copy of it to the first free cell of its
 * petal in 1 s; once there, looking at the copy takes it back. The objects of a full petal ignore the gaze, a
 * flying copy too. A petal whose values add up to the pistil shows its aura; when all of them do, every object
 * ignores the gaze, a goal is counted and, after the win transition, a new number is drawn.
 */
final class FlowerBoard {

    static final String SOURCE_STYLE_CLASS = "flowerofnumbers-source";
    static final String TOKEN_STYLE_CLASS = "flowerofnumbers-token";
    static final String AURA_STYLE_CLASS = "flowerofnumbers-aura";
    static final String PISTIL_STYLE_CLASS = "flowerofnumbers-pistil";
    static final String GAUGE_STYLE_CLASS = "flowerofnumbers-gauge";
    /** Node property holding the {@link Source} of a number object or of its copy. */
    static final String SOURCE_PROPERTY = "flowerofnumbers.source";
    /** Node property holding the value of the pistil. */
    static final String PISTIL_PROPERTY = "flowerofnumbers.pistil";
    /** Node property holding the text of a word or a number picture. */
    static final String TEXT_PROPERTY = "flowerofnumbers.text";

    /** v1: a chosen object reaches its petal in 1 s (at animation speed 1). */
    private static final Duration FLIGHT = Duration.millis(1000);
    /** v1 {@code playWinTransition(500, …)}. */
    private static final java.time.Duration WIN_DELAY = java.time.Duration.ofMillis(500);

    private final GameContext context;
    private final Flower flower = new Flower();
    private final PistilDraw pistilDraw = new PistilDraw();
    private final TextPictures texts;
    private final Rectangle pistil = new Rectangle(0, 0, 10, 10);
    private final Map<Petal, Rectangle> auras = new EnumMap<>(Petal.class);
    private final Map<Petal, List<NumberButton>> sources = new EnumMap<>(Petal.class);
    private final List<NumberButton> tokens = new ArrayList<>();
    /** One flight per cell, created once: a cell receives a new copy only after its copy has landed and left. */
    private final Map<Petal, Timeline[]> flights = new EnumMap<>(Petal.class);
    private final double maxNumberWidth;
    private final double maxDigitWidth;
    private final double maxWordWidth;

    FlowerBoard(GameContext context) {
        this.context = context;
        this.texts = new TextPictures(context.settings().backgroundStyle());
        this.maxNumberWidth = TextPictures.maxWidth(numbers(Flower.NUMBER_LIMIT));
        this.maxDigitWidth = TextPictures.maxWidth(numbers(Petal.DIGITS.numberOfObjects()));
        this.maxWordWidth = TextPictures.maxWidth(NumberWords.allLanguages(context.translations()));
        for (Petal petal : Petal.values()) {
            Timeline[] cells = new Timeline[petal.capacity()];
            for (int index = 0; index < cells.length; index++) {
                cells[index] = context.scope().animate(new Timeline());
            }
            flights.put(petal, cells);
        }
    }

    private static List<String> numbers(int last) {
        return IntStream.rangeClosed(1, last).mapToObj(Integer::toString).toList();
    }

    void start() {
        ObservableList<Node> children = context.root().getChildren();
        children.add(square(context.assets().image("images/flower.png")));
        children.add(createPistil());
        for (Petal petal : Petal.values()) {
            Rectangle aura = square(context.assets().image("images/auras/" + petal.resourceName() + ".png"));
            aura.setVisible(false);
            aura.getStyleClass().addAll(AURA_STYLE_CLASS, AURA_STYLE_CLASS + "-" + petal.resourceName());
            auras.put(petal, aura);
            children.add(aura);
        }
        for (Source source : FlowerLayout.sources()) {
            NumberButton button = new NumberButton(context, picture(source), source.size());
            button.bindCentre(source.x(), source.y());
            tag(button, source, SOURCE_STYLE_CLASS);
            button.arm(() -> chosen(button, source));
            sources.computeIfAbsent(source.petal(), petal -> new ArrayList<>()).add(button);
            children.add(button.node());
        }
        newRound();
    }

    /** v1 {@code createRectangle}: a square as high as the area, centred horizontally. */
    private Rectangle square(Image image) {
        Rectangle rectangle = new Rectangle(0, 0, 10, 10);
        rectangle.setFill(new ImagePattern(image));
        rectangle.setMouseTransparent(true);
        rectangle.widthProperty().bind(context.heightProperty());
        rectangle.heightProperty().bind(context.heightProperty());
        rectangle.xProperty().bind(context.widthProperty().subtract(context.heightProperty()).divide(2));
        return rectangle;
    }

    private Rectangle createPistil() {
        Image image = texts.render("0", maxNumberWidth);
        pistil.setFill(new ImagePattern(image));
        pistil.setMouseTransparent(true);
        pistil.widthProperty().bind(context.widthProperty().multiply(FlowerLayout.PISTIL_WIDTH));
        pistil.heightProperty().bind(context.widthProperty().multiply(FlowerLayout.PISTIL_WIDTH)
            .multiply(image.getHeight()).divide(image.getWidth()));
        pistil.layoutXProperty().bind(context.widthProperty().multiply(0.50).subtract(pistil.widthProperty().divide(2)));
        pistil.layoutYProperty().bind(context.heightProperty().multiply(0.50).subtract(pistil.heightProperty().divide(2)));
        pistil.getStyleClass().add(PISTIL_STYLE_CLASS);
        return pistil;
    }

    private Image picture(Source source) {
        return switch (source.petal()) {
            case DIGITS -> texts.render(Integer.toString(source.value()), maxDigitWidth);
            case WORDS -> texts.render(word(source.value()), maxWordWidth);
            default -> context.assets().image(source.picture().orElseThrow());
        };
    }

    private String word(int value) {
        return context.translations().text(NumberWords.key(value));
    }

    private void tag(NumberButton button, Source source, String styleClass) {
        button.node().getStyleClass().add(styleClass);
        button.node().getProperties().put(SOURCE_PROPERTY, source);
        if (source.petal() == Petal.DIGITS) {
            button.node().getProperties().put(TEXT_PROPERTY, Integer.toString(source.value()));
        } else if (source.petal() == Petal.WORDS) {
            button.node().getProperties().put(TEXT_PROPERTY, word(source.value()));
        }
    }

    /** v1 {@code launch}: a new number in the pistil, different from the previous one. */
    private void newRound() {
        flower.setPistil(pistilDraw.next(context.random()));
        pistil.setFill(new ImagePattern(texts.render(Integer.toString(flower.pistil()), maxNumberWidth)));
        pistil.getProperties().put(PISTIL_PROPERTY, flower.pistil());
    }

    /** v1 {@code dispose} then {@code launch}, after the win transition. */
    private void nextRound() {
        flower.init();
        for (Petal petal : Petal.values()) {
            auras.get(petal).setVisible(false);
            updateSources(petal);
            for (Timeline flight : flights.get(petal)) {
                flight.stop();
            }
        }
        for (NumberButton token : tokens) {
            token.disarm();
            context.root().getChildren().remove(token.node());
        }
        tokens.clear();
        newRound();
    }

    /** An object was chosen: a copy flies to the first free cell of its petal. */
    private void chosen(NumberButton button, Source source) {
        Petal petal = source.petal();
        int index = flower.add(petal, source.value());
        updateSources(petal);
        if (flower.isComplete()) {
            disableAll();
        }

        NumberButton token = new NumberButton(context, button.picture().getImage(), source.size());
        token.setDisable(true);
        token.node().setLayoutX(button.node().getLayoutX());
        token.node().setLayoutY(button.node().getLayoutY());
        tag(token, source, TOKEN_STYLE_CLASS);
        tokens.add(token);
        context.root().getChildren().add(token.node());

        Point cell = FlowerLayout.cell(petal, index);
        double width = context.widthProperty().get();
        double height = context.heightProperty().get();
        Timeline flight = flights.get(petal)[index];
        flight.stop();
        flight.getKeyFrames().setAll(new KeyFrame(FLIGHT,
            new KeyValue(token.node().layoutXProperty(),
                width * cell.x() - token.picture().getFitWidth() / 2, Interpolator.EASE_OUT),
            new KeyValue(token.node().layoutYProperty(),
                height * cell.y() - token.picture().getFitHeight() / 2, Interpolator.EASE_OUT)));
        flight.setOnFinished(event -> landed(token, petal, index, cell));
        flight.setRate(context.settings().animationSpeedRatio());
        flight.playFromStart();
    }

    private void landed(NumberButton token, Petal petal, int index, Point cell) {
        token.bindCentre(cell.x(), cell.y());
        updateAura(petal);
        if (flower.isComplete()) {
            win();
        } else {
            token.setDisable(false);
            token.arm(() -> takenBack(token, petal, index));
        }
    }

    /** A copy was looked at on its petal: it leaves, its value with it. */
    private void takenBack(NumberButton token, Petal petal, int index) {
        flower.remove(petal, index);
        updateSources(petal);
        updateAura(petal);
        if (flower.isComplete()) {
            disableAll();
            win();
        }
        token.disarm();
        tokens.remove(token);
        context.root().getChildren().remove(token.node());
    }

    /** v1 {@code checkIfPetalIsFull}: the objects of a full petal ignore the gaze. */
    private void updateSources(Petal petal) {
        boolean full = flower.petalIsFull(petal);
        for (NumberButton button : sources.get(petal)) {
            button.setDisable(full);
        }
    }

    /** v1 {@code checkIfPetalIsComplete}. */
    private void updateAura(Petal petal) {
        auras.get(petal).setVisible(flower.petalIsComplete(petal));
    }

    /** v1 {@code checkIfFlowerIsComplete(true, …)}: every object and copy ignores the gaze. */
    private void disableAll() {
        sources.values().forEach(buttons -> buttons.forEach(button -> button.setDisable(true)));
        tokens.forEach(token -> token.setDisable(true));
    }

    /** v1 {@code checkIfFlowerIsComplete(…, true)}: a goal, the win transition, then a new number. */
    private void win() {
        if (flower.claimWin()) {
            context.stats().goalReached();
            context.celebrate(WIN_DELAY, this::nextRound);
        }
    }
}
