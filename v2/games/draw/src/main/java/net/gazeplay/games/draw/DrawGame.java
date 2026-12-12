package net.gazeplay.games.draw;

import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import net.gazeplay.games.draw.logic.Scribble;
import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazeChannel;
import net.gazeplay.sdk.GazePlayGame;
import net.gazeplay.sdk.NoVariant;

/**
 * Scribble (v1 {@code DrawApplication}): a black drawing area framed in white, in the middle of the screen, where the
 * gaze or the pointer draws. Each entry starts a new line in the next colour of the rainbow and counts as a goal;
 * the line follows every pointer move and one eye-tracker move in five, as in v1 ({@link Scribble}).
 */
@GazePlayGame(id = "draw", legacyName = "Scribble", category = {GameCategory.ACTION_REACTION, GameCategory.MULTIMEDIA})
public final class DrawGame implements Game<NoVariant> {

    static final String CANVAS_STYLE = "draw-canvas";

    /** v1 width of the white frame. */
    private static final double FRAME_WIDTH = 5;

    private final Scribble scribble = new Scribble();

    @Override
    public void start(GameContext context, NoVariant variant) {
        Canvas canvas = new Canvas(context.widthProperty().get() / Scribble.AREA_DIVISOR,
            context.heightProperty().get() / Scribble.AREA_DIVISOR);
        canvas.widthProperty().bind(context.widthProperty().divide(Scribble.AREA_DIVISOR));
        canvas.heightProperty().bind(context.heightProperty().divide(Scribble.AREA_DIVISOR));
        canvas.getStyleClass().add(CANVAS_STYLE);
        GraphicsContext graphics = canvas.getGraphicsContext2D();
        graphics.setLineWidth(Scribble.LINE_WIDTH);

        Rectangle frame = new Rectangle(canvas.getWidth(), canvas.getHeight());
        frame.setStrokeWidth(FRAME_WIDTH);
        frame.setStroke(Color.WHITE);
        frame.setFill(Color.BLACK);
        frame.widthProperty().bind(canvas.widthProperty());
        frame.heightProperty().bind(canvas.heightProperty());

        // v1: a StackPane of the size of the scene, centring the area.
        StackPane layout = new StackPane(frame, canvas);
        layout.prefWidthProperty().bind(context.widthProperty());
        layout.prefHeightProperty().bind(context.heightProperty());
        layout.minWidthProperty().bind(context.widthProperty());
        layout.minHeightProperty().bind(context.heightProperty());
        layout.maxWidthProperty().bind(context.widthProperty());
        layout.maxHeightProperty().bind(context.heightProperty());
        context.root().getChildren().add(layout);

        // v1: MOUSE_* handlers and GAZE_* filters on the canvas; one path shared by both channels.
        context.gaze().onGaze(canvas, (channel, type, x, y) -> {
            switch (type) {
                case ENTERED -> {
                    context.stats().goalReached();
                    graphics.setStroke(Color.web(scribble.nextColour()));
                    graphics.beginPath();
                }
                case MOVED -> {
                    if (channel == GazeChannel.POINTER
                        || scribble.drawsTrackerMove(x, y, canvas.getWidth(), canvas.getHeight())) {
                        graphics.lineTo(x, y);
                        graphics.stroke();
                    }
                }
                case EXITED -> graphics.closePath();
            }
        });
    }
}
