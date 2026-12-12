package net.gazeplay.games.colors;

import javafx.geometry.Insets;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;

/**
 * v1 {@code ColorBox}: a toggle button showing a colour, in a stack pane where the shared fixation gauge is put while
 * the box is looked at. Its gaze and clicks are wired by {@link ToolBox}.
 */
final class ColorBox extends StackPane {

    /** v1 style class of the selected box (white background in the v1 style sheets). */
    static final String SELECTED_STYLE = "selectedColorBox";
    private static final String SELECTED_BACKGROUND = "-fx-background-color: white;";

    /**
     * Selected only by the game: a click does not toggle it by itself (v1: a click on the selected box unselected it
     * on screen while it stayed the colour used; with {@code GAZE_DRIVEN_CURSOR}, whose clicks the game ignores,
     * the box shown would no longer be the colour used).
     */
    private final ToggleButton button = new ToggleButton() {
        @Override
        public void fire() {
            // the game selects the boxes (ToolBox)
        }
    };
    private final Rectangle graphic;
    private int color;

    /**
     * @param color        opaque ARGB colour
     * @param group        v1 toggle group (one for the tool box, one for the custom colours)
     * @param boxWidth     v1 tool box width (the graphic takes 99 % of it, the padding 1 % on each side)
     * @param boxHeight    v1 {@code computeHeight()}
     */
    ColorBox(int color, ToggleGroup group, double boxWidth, double boxHeight) {
        this.color = color;
        graphic = new Rectangle(99d * boxWidth / 100, boxHeight, toFx(color));
        button.setToggleGroup(group);
        setBoxSize(boxWidth, boxHeight);
        button.setGraphic(graphic);
        button.setOpacity(1);
        getChildren().add(button);
    }

    static Color toFx(int argb) {
        return Color.rgb((argb >>> 16) & 0xFF, (argb >>> 8) & 0xFF, argb & 0xFF);
    }

    /** v1: graphic 99 % of the tool box width, padding 1 % of it, height computed from the free space. */
    void setBoxSize(double boxWidth, double boxHeight) {
        double padding = boxWidth / 100d;
        button.setPadding(new Insets(padding));
        graphic.setWidth(99d * boxWidth / 100d);
        graphic.setHeight(boxHeight);
    }

    /** The gaze target (v1: the events of the toggle button). */
    ToggleButton button() {
        return button;
    }

    int color() {
        return color;
    }

    void setColor(int argb) {
        color = argb;
        graphic.setFill(toFx(argb));
    }

    void select() {
        button.setSelected(true);
        button.getStyleClass().add(SELECTED_STYLE);
        button.setStyle(SELECTED_BACKGROUND);
    }

    void unselect() {
        button.setSelected(false);
        button.getStyleClass().remove(SELECTED_STYLE);
        if (!button.getStyleClass().contains(SELECTED_STYLE)) {
            button.setStyle("");
        }
    }
}
