package net.gazeplay.app;

import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import net.gazeplay.core.gaze.FxGazeService;
import net.gazeplay.core.session.DefaultGameScope;
import net.gazeplay.sdk.DwellRegistration;
import net.gazeplay.sdk.DwellSpec;

import java.time.Duration;
import java.util.function.LongSupplier;

/**
 * A tile of the profile and settings screens, with the rules of the menu tiles ({@code Navigator}):
 * <ul>
 *   <li>by gaze: v1 button timing (300 ms + {@code FIXATION_LENGTH}) with a gauge, armed only once neither the
 *       gaze nor the pointer is on it (a screen never chains by itself);</li>
 *   <li>by click, unless the pointer is driven by the gaze through a program that also clicks
 *       ({@code GAZE_DRIVEN_CURSOR}) and the tile is selectable by gaze;</li>
 *   <li>a press right after the screen appeared is ignored (double press).</li>
 * </ul>
 * Every gaze registration goes to the screen's scope.
 */
final class SelectionTile {

    static final double WIDTH = 280;
    static final double PICTURE_WIDTH = WIDTH - 24;
    static final double PICTURE_HEIGHT = PICTURE_WIDTH / 2;
    private static final long SCREEN_CHANGE_GUARD_NANOS = 400_000_000L;

    private SelectionTile() {
    }

    /**
     * @param picture          decoded in the background at {@link #PICTURE_WIDTH} x {@link #PICTURE_HEIGHT}, or null
     * @param byGaze           false: click only (like the in-game home button)
     * @param fixation         {@code FIXATION_LENGTH}
     * @param gazeDrivenCursor {@code GAZE_DRIVEN_CURSOR} set
     * @param screenShownAt    {@link System#nanoTime()} when the screen appeared
     */
    static VBox create(FxGazeService gaze, DefaultGameScope scope, String label, Image picture, Runnable action,
                       boolean byGaze, Duration fixation, boolean gazeDrivenCursor, LongSupplier screenShownAt) {
        VBox tile = new VBox(8);
        tile.getStyleClass().add("tile");
        tile.setAlignment(Pos.CENTER);
        tile.setPrefWidth(WIDTH);
        if (picture != null) {
            ImageView view = new ImageView(picture);
            view.setFitWidth(PICTURE_WIDTH);
            view.setFitHeight(PICTURE_HEIGHT);
            view.setPreserveRatio(true);
            // Fixed box: a picture still loading must never resize the tile and slide others under the gaze.
            StackPane box = new StackPane(view);
            box.setMinSize(PICTURE_WIDTH, PICTURE_HEIGHT);
            box.setPrefSize(PICTURE_WIDTH, PICTURE_HEIGHT);
            box.setMaxSize(PICTURE_WIDTH, PICTURE_HEIGHT);
            tile.getChildren().add(box);
        }
        Label name = new Label(label);
        name.getStyleClass().add("tile-label");
        name.setWrapText(true);
        tile.getChildren().add(name);
        if (byGaze) {
            ProgressBar progress = new ProgressBar(0);
            progress.setMaxWidth(Double.MAX_VALUE);
            progress.setMouseTransparent(true);
            tile.getChildren().add(progress);
            DwellRegistration dwell = gaze.registerDwellArmedAfterLeave(tile, DwellSpec.button(fixation), action);
            progress.progressProperty().bind(dwell.progressProperty());
            progress.visibleProperty().bind(dwell.progressProperty().greaterThan(0));
            scope.add(dwell::close);
            scope.add(progress.progressProperty()::unbind);
            scope.add(progress.visibleProperty()::unbind);
            if (gazeDrivenCursor) {
                // A click of the program driving the pointer would select on the next screen.
                return tile;
            }
        }
        tile.addEventHandler(MouseEvent.MOUSE_PRESSED, event -> {
            if (System.nanoTime() - screenShownAt.getAsLong() > SCREEN_CHANGE_GUARD_NANOS) {
                action.run();
            }
        });
        return tile;
    }
}
