package net.gazeplay.games.colors;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.ToggleGroup;
import javafx.scene.image.ImageView;
import javafx.scene.layout.Background;
import javafx.scene.layout.BackgroundFill;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import net.gazeplay.games.colors.logic.Palette;
import net.gazeplay.gaze.GazeEventType;
import net.gazeplay.sdk.BackgroundStyle;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazeRegistration;

import java.util.ArrayList;
import java.util.List;

/**
 * v1 {@code ColorToolBox}, on the right fifth of the game area: the button that stops or resumes the colouring, the
 * custom colour button and its box, the five colours, and the caregiver's "load", "save" and "print" buttons. Also
 * the custom colour panel (v1 {@code CustomColorPicker}, a second window in v1), here a modal layer of the game area.
 */
final class ToolBox {

    static final String TOOL_BOX_STYLE = "colors-tool-box";
    static final String BOX_STYLE = "colors-box-";
    static final String CUSTOM_BOX_STYLE = "colors-custom-box";
    static final String CUSTOM_COLOR_STYLE = "colors-custom-color-";
    static final String COLORIZE_STYLE = "colors-colorize";
    static final String STOP_COLORIZE_STYLE = "colors-stop-colorize";
    static final String CUSTOM_BUTTON_STYLE = "colors-custom-button";
    static final String LAYER_STYLE = "colors-custom-layer";
    static final String CLOSE_STYLE = "colors-custom-close";
    static final String LOAD_STYLE = "colors-load";
    static final String SAVE_STYLE = "colors-save";
    static final String PRINT_STYLE = "colors-print";

    /** v1 {@code bg-colored} of the default theme (silver and gold): the v2 has no themes. */
    static final String BG_COLORED = "-fx-background-color: linear-gradient(goldenrod, gold);";

    private final GameContext context;
    private final ColorsGame game;
    private final double buttonSize;
    private final Pane pane = new Pane();
    private final List<ColorBox> colorBoxes = new ArrayList<>();
    private final ColorBox customBox;
    private final List<ColorBox> customColors = new ArrayList<>();
    /** v1 {@code progressIndicator}: one gauge for every colour box, moved into the box looked at. */
    private final FixationGauge boxGauge;
    private final StackPane colorizePane;
    private final StackPane stopColorizePane;
    private final StackPane layer;
    private final Pane picker;
    private final VBox pickerContent;
    private final double initialBoxWidth;
    private ColorBox selected;
    private boolean dialogOpen;
    private boolean previousEnableColor;
    private GazeRegistration modal;

    /**
     * @param followers where the gauge of the custom colour button is drawn (v1: the game area)
     */
    ToolBox(GameContext context, ColorsGame game, Pane followers, double width, double height) {
        this.context = context;
        this.game = game;
        // v1 colorizeButtonsSizePx
        this.buttonSize = height / 12;
        this.initialBoxWidth = width / 5;
        boxGauge = new FixationGauge(context);
        boxGauge.node().setMouseTransparent(true);
        pane.getStyleClass().add(TOOL_BOX_STYLE);
        if (context.settings().backgroundStyle() == BackgroundStyle.DARK) {
            pane.setStyle(BG_COLORED);
        }

        BorderPane thisRoot = new BorderPane();
        pane.getChildren().add(thisRoot);
        VBox mainPane = new VBox();
        thisRoot.setCenter(mainPane);
        mainPane.setAlignment(Pos.CENTER);
        thisRoot.prefWidthProperty().bind(pane.widthProperty());
        mainPane.prefWidthProperty().bind(thisRoot.widthProperty());
        mainPane.setSpacing(0);

        colorizePane = new StackPane(imageButton("images/palette.png", buttonSize));
        stopColorizePane = new StackPane(imageButton("images/stop.png", 0));
        colorizePane.getStyleClass().add(COLORIZE_STYLE);
        stopColorizePane.getStyleClass().add(STOP_COLORIZE_STYLE);
        thisRoot.setTop(colorizationPane());
        thisRoot.setBottom(imageManager());

        ToggleGroup group = new ToggleGroup();
        double boxHeight = boxHeight(height);
        for (int i = 0; i < Palette.TOOL_BOX.size(); i++) {
            ColorBox box = new ColorBox(Palette.TOOL_BOX.get(i), group, initialBoxWidth, boxHeight);
            box.getStyleClass().add(BOX_STYLE + i);
            colorBoxes.add(box);
            wire(box, () -> select(box));
        }
        selected = colorBoxes.get(0);
        selected.select();

        customBox = new ColorBox(Palette.CUSTOM_BOX_START, group, initialBoxWidth, boxHeight);
        customBox.getStyleClass().add(CUSTOM_BOX_STYLE);
        wire(customBox, () -> select(customBox));

        Button customButton = imageButton("images/add-button-inside-black-circle.png", buttonSize);
        customButton.getStyleClass().add(CUSTOM_BUTTON_STYLE);
        customButton.prefWidthProperty().bind(customBox.widthProperty());
        FollowerGauge customGauge = new FollowerGauge(context, followers);
        customGauge.gauge().setOnFinish(this::openCustomColors);
        context.gaze().onGaze(customButton, (type, x, y) -> {
            if (type == GazeEventType.ENTERED) {
                customGauge.moveTo(customButton, x, y);
                customGauge.gauge().start();
            } else if (type == GazeEventType.MOVED) {
                customGauge.moveTo(customButton, x, y);
            } else {
                customGauge.gauge().stop();
            }
        });
        context.caregiver().onClick(customButton, this::openCustomColors);

        // v1 updatePallet: the custom colour button and box, then the five colours.
        mainPane.getChildren().add(new VBox(customButton, customBox));
        mainPane.getChildren().addAll(colorBoxes.subList(0, Palette.TOOL_BOX_SHOWN));

        // Added last, so that it is drawn over the boxes until a box takes it.
        pane.getChildren().add(boxGauge.node());
        boxGauge.node().toFront();

        pane.prefHeightProperty().bind(context.heightProperty());
        pane.minHeightProperty().bind(context.heightProperty());
        pane.maxHeightProperty().bind(context.heightProperty());

        picker = new Pane();
        pickerContent = new VBox();
        layer = new StackPane();
        buildCustomColors(boxHeight);
        layout(width, height);
    }

    /** The tool box node, placed in the game area by {@link #layout}. */
    Pane node() {
        return pane;
    }

    /** v1 colour selected for the paint bucket. */
    int selectedColor() {
        return selected.color();
    }

    /** v1 {@code updateToolBox} and the colour boxes' sizes, for a game area of {@code width} x {@code height}. */
    void layout(double width, double height) {
        double toolBoxWidth = toolBoxWidth(width);
        pane.setPrefWidth(toolBoxWidth);
        pane.setTranslateX(width - toolBoxWidth);
        double boxHeight = boxHeight(height);
        for (ColorBox box : colorBoxes) {
            box.setBoxSize(toolBoxWidth, boxHeight);
        }
        customBox.setBoxSize(toolBoxWidth, boxHeight);
        for (ColorBox box : customColors) {
            box.setBoxSize(toolBoxWidth, boxHeight);
        }
        layer.setPrefSize(width, height);
        layer.setMinSize(width, height);
        layer.setMaxSize(width, height);
    }

    /** v1: the tool box takes a fifth of the width. */
    static double toolBoxWidth(double width) {
        return width / 5;
    }

    /** v1 {@code ColorBox.computeHeight}: free height shared by the five colours and the custom box. */
    private double boxHeight(double height) {
        double colorBoxPadding = initialBoxWidth / 100d;
        double freeSpace = height - ((2 * colorBoxPadding) * Palette.TOOL_BOX_SHOWN + 3 * buttonSize);
        return freeSpace / (Palette.TOOL_BOX_SHOWN + 1);
    }

    /** v1 {@code ColorsGame.setEnableColorization} seen from the tool box: shows the matching button. */
    void showColorization(boolean enabled) {
        colorizePane.setVisible(enabled);
        stopColorizePane.setVisible(!enabled);
    }

    private Button imageButton(String path, double prefHeight) {
        ImageView view = new ImageView(context.assets().image(path, buttonSize, buttonSize));
        Button button = new Button("", view);
        button.setPrefHeight(prefHeight);
        button.setOpacity(1);
        return button;
    }

    /** v1 {@code buildColorizationPane}: one gauge for both buttons, each stopping or resuming the colouring. */
    private StackPane colorizationPane() {
        FixationGauge gauge = new FixationGauge(context);
        ProgressIndicator indicator = gauge.node();
        indicator.setMouseTransparent(true);
        gauge.setOnFinish(() -> game.setEnableColorization(!game.isColorizationEnabled()));
        for (StackPane button : List.of(colorizePane, stopColorizePane)) {
            // v1 GazeIndicator.addNodeToListen: both panes, the hidden one too (the eye tracker reaches it).
            context.gaze().onGaze(button, (type, x, y) -> {
                if (type == GazeEventType.ENTERED) {
                    gauge.start();
                } else if (type == GazeEventType.EXITED) {
                    gauge.stop();
                }
            });
        }
        stopColorizePane.setVisible(false);
        return new StackPane(colorizePane, stopColorizePane, indicator);
    }

    /** v1 {@code buildImageManager}: the caregiver's buttons, by click only. */
    private HBox imageManager() {
        HBox bottomBox = new HBox(7);
        bottomBox.setPadding(new Insets(0, 5, 0, 5));
        Button load = textButton("button.load", LOAD_STYLE);
        Button save = textButton("button.save", SAVE_STYLE);
        Button print = textButton("button.print", PRINT_STYLE);
        context.caregiver().onClick(load, game::loadPicture);
        context.caregiver().onClick(save, game::savePicture);
        context.caregiver().onClick(print, game::printPicture);
        bottomBox.getChildren().addAll(load, save, print);
        return bottomBox;
    }

    private Button textButton(String key, String style) {
        Button button = new Button(context.translations().text(key));
        button.setPrefHeight(buttonSize / 2);
        button.setOpacity(1);
        button.getStyleClass().add(style);
        return button;
    }

    /**
     * v1 {@code ColorEventHandler}: the gaze on a box that is not selected starts the shared gauge in it; the action
     * runs at the end of the fixation, or at once on a click. Nothing happens on the selected box (tested at every
     * event, as v1).
     */
    private void wire(ColorBox box, Runnable action) {
        ProgressIndicator indicator = boxGauge.node();
        context.gaze().onGaze(box.button(), (type, x, y) -> {
            if (selected == box) {
                return;
            }
            if (type == GazeEventType.ENTERED) {
                if (!box.getChildren().contains(indicator)) {
                    box.getChildren().add(indicator);
                }
                double size = box.button().getHeight() / 1.5;
                indicator.setMinSize(size, size);
                boxGauge.setOnFinish(action);
                indicator.toFront();
                boxGauge.start();
            } else if (type == GazeEventType.EXITED) {
                box.getChildren().remove(indicator);
                boxGauge.stop();
            }
        });
        context.caregiver().onClick(box.button(), () -> {
            if (selected != box) {
                action.run();
            }
        });
    }

    /** v1 {@code ColorBox.action}. */
    private void select(ColorBox box) {
        selected.unselect();
        boxGauge.stop();
        box.select();
        selected = box;
    }

    /** v1 {@code CustomColorPicker}: the panel of custom colours over the game, and its close button. */
    private void buildCustomColors(double boxHeight) {
        picker.setStyle(BG_COLORED);
        picker.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        pickerContent.setSpacing(5);
        pickerContent.setAlignment(Pos.CENTER);
        pickerContent.setPadding(new Insets(5, 5, 15, 5));
        picker.getChildren().add(pickerContent);

        GridPane colorGrid = new GridPane();
        colorGrid.setVgap(5);
        colorGrid.setHgap(5);
        ToggleGroup group = new ToggleGroup();
        for (int i = 0; i < Palette.CUSTOM_SHOWN; i++) {
            int color = Palette.CUSTOM.get(i);
            ColorBox box = new ColorBox(color, group, initialBoxWidth, boxHeight);
            box.getStyleClass().add(CUSTOM_COLOR_STYLE + i);
            customColors.add(box);
            // v1 CustomColorBox.action: the custom box of the tool box takes the colour and is selected.
            wire(box, () -> {
                if (dialogOpen) {
                    customBox.setColor(box.color());
                    select(customBox);
                }
            });
            colorGrid.add(box, i % Palette.CUSTOM_PER_ROW, i / Palette.CUSTOM_PER_ROW);
        }
        pickerContent.getChildren().add(colorGrid);

        ImageView closeImage = new ImageView(context.assets().image("images/error.png", buttonSize, buttonSize));
        Button closeButton = new Button("", closeImage);
        closeButton.setPrefHeight(closeImage.getImage().getHeight());
        closeButton.getStyleClass().add(CLOSE_STYLE);
        pickerContent.getChildren().add(closeButton);

        FollowerGauge closeGauge = new FollowerGauge(context, picker);
        closeGauge.gauge().setOnFinish(this::closeCustomColors);
        context.gaze().onGaze(closeButton, (type, x, y) -> {
            if (type == GazeEventType.ENTERED) {
                closeGauge.moveTo(closeButton, x, y);
                closeGauge.gauge().start();
            } else if (type == GazeEventType.MOVED) {
                closeGauge.moveTo(closeButton, x, y);
            } else {
                closeGauge.gauge().stop();
            }
        });
        context.caregiver().onClick(closeButton, this::closeCustomColors);

        // A background over the whole game area: the pointer no longer reaches the game behind (v1: a modal window).
        layer.setBackground(new Background(new BackgroundFill(Color.color(0, 0, 0, 0.5), null, null)));
        layer.getStyleClass().add(LAYER_STYLE);
        layer.getChildren().add(picker);
    }

    /** v1 {@code customColorButtonHandler}: opens the custom colours and stops the colouring meanwhile. */
    private void openCustomColors() {
        if (dialogOpen) {
            return;
        }
        dialogOpen = true;
        previousEnableColor = game.isColorizationEnabled();
        if (previousEnableColor) {
            game.setEnableColorization(false);
        }
        context.root().getChildren().add(layer);
        modal = context.gaze().modal(layer);
    }

    /** v1 close request of the custom colour window: the colouring is resumed if it was on. */
    private void closeCustomColors() {
        if (!dialogOpen) {
            return;
        }
        dialogOpen = false;
        modal.close();
        modal = null;
        context.root().getChildren().remove(layer);
        game.setEnableColorization(previousEnableColor);
    }
}
