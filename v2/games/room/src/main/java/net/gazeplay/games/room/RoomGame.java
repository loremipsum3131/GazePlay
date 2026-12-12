package net.gazeplay.games.room;

import javafx.geometry.Pos;
import javafx.scene.AmbientLight;
import javafx.scene.Group;
import javafx.scene.PerspectiveCamera;
import javafx.scene.PointLight;
import javafx.scene.SubScene;
import javafx.scene.image.Image;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.paint.Color;
import javafx.scene.paint.ImagePattern;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.Box;
import javafx.scene.shape.Rectangle;
import javafx.scene.transform.Rotate;
import javafx.scene.transform.Translate;
import net.gazeplay.games.room.logic.CameraAngles;
import net.gazeplay.games.room.logic.CameraAngles.Arrow;
import net.gazeplay.gaze.GazeEventType;
import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazeChannel;
import net.gazeplay.sdk.GazePlayGame;
import net.gazeplay.sdk.NoVariant;

import java.util.Locale;

/**
 * The room (v1 {@code Room}): a 3D room seen from its centre, with four arrows around the view. Each gaze or pointer
 * move on an arrow turns the camera a little in its direction (0.1 degree per eye-tracker move, 0.25 degree per
 * pointer move, as in v1). Exploration only: no goal.
 */
@GazePlayGame(id = "room", legacyName = "Room", category = GameCategory.ACTION_REACTION)
public final class RoomGame implements Game<NoVariant> {

    static final String VIEW_STYLE = "room-view";
    static final String ARROW_STYLE = "room-arrow";

    /** v1 size of the room: {@code xLength} (width and depth) and {@code yLength} (height). */
    private static final double ROOM_LENGTH = 1600;
    private static final double ROOM_HEIGHT = 500;
    /** v1 thickness of a wall. */
    private static final double WALL_THICKNESS = 0.1;

    private final CameraAngles angles = new CameraAngles();

    @Override
    public void start(GameContext context, NoVariant variant) {
        double width = context.widthProperty().get();
        double height = context.heightProperty().get();
        double arrowWidth = width / 12;
        double arrowHeight = height / 12;

        Rectangle north = arrow(context, Arrow.NORTH, arrowWidth, arrowHeight);
        Rectangle west = arrow(context, Arrow.WEST, arrowWidth, arrowHeight);
        Rectangle east = arrow(context, Arrow.EAST, arrowWidth, arrowHeight);
        Rectangle south = arrow(context, Arrow.SOUTH, arrowWidth, arrowHeight);

        Group objects = new Group();
        objects.getChildren().addAll(
            wall(context, "top_bottom", Axis.Y, -1),
            wall(context, "top_bottom", Axis.Y, 1),
            wall(context, "back", Axis.Z, -1),
            wall(context, "front", Axis.Z, 1),
            wall(context, "left", Axis.X, -1),
            wall(context, "right", Axis.X, 1));

        SubScene view = new SubScene(objects, width - west.getWidth() - east.getWidth(),
            height - north.getHeight() - south.getHeight());
        view.getStyleClass().add(VIEW_STYLE);

        Rotate rotateX = new Rotate(0, Rotate.X_AXIS);
        Rotate rotateY = new Rotate(0, Rotate.Y_AXIS);
        PerspectiveCamera camera = new PerspectiveCamera(true);
        camera.setVerticalFieldOfView(false);
        camera.setNearClip(0.1);
        camera.setFarClip(2000.0);
        camera.getTransforms().addAll(rotateY, rotateX, new Translate(0, 0, -ROOM_LENGTH / 2));
        objects.getChildren().add(new PointLight(Color.GAINSBORO));
        objects.getChildren().add(new AmbientLight(Color.WHITE));
        view.setCamera(camera);

        BorderPane layout = new BorderPane(view);
        HBox top = new HBox(north);
        top.setAlignment(Pos.CENTER);
        layout.setTop(top);
        HBox bottom = new HBox(south);
        bottom.setAlignment(Pos.CENTER);
        layout.setBottom(bottom);
        layout.setLeft(west);
        layout.setRight(east);
        BorderPane.setAlignment(west, Pos.CENTER);
        BorderPane.setAlignment(east, Pos.CENTER);
        context.root().getChildren().add(layout);

        // v1: a GAZE_MOVED handler and a MOUSE_MOVED handler on each arrow, with different steps.
        for (Rectangle each : new Rectangle[] {north, south, west, east}) {
            Arrow arrow = (Arrow) each.getUserData();
            context.gaze().onGaze(each, (channel, type, x, y) -> {
                if (type == GazeEventType.MOVED) {
                    angles.move(arrow, channel == GazeChannel.POINTER
                        ? CameraAngles.POINTER_STEP : CameraAngles.EYE_TRACKER_STEP);
                    rotateX.setAngle(angles.pitch());
                    rotateY.setAngle(angles.yaw());
                }
            });
        }
    }

    /** v1 arrow: the picture decoded to fit a twelfth of the game area, in a rectangle of the decoded size. */
    private static Rectangle arrow(GameContext context, Arrow arrow, double width, double height) {
        String name = arrow.name().charAt(0) + arrow.name().substring(1).toLowerCase(Locale.ROOT);
        Image image = context.assets().image("images/arrow" + name + ".png", width, height);
        Rectangle rectangle = new Rectangle(image.getWidth(), image.getHeight());
        rectangle.setFill(new ImagePattern(image));
        rectangle.setUserData(arrow);
        rectangle.getStyleClass().addAll(ARROW_STYLE, ARROW_STYLE + "-" + arrow.name().toLowerCase(Locale.ROOT));
        return rectangle;
    }

    private enum Axis {
        X, Y, Z
    }

    /** v1 {@code Wall}: a thin box carrying its picture, on one side of the room. */
    private static Box wall(GameContext context, String picture, Axis axis, int side) {
        Box box = switch (axis) {
            case X -> {
                Box wall = new Box(WALL_THICKNESS, ROOM_HEIGHT, ROOM_LENGTH);
                wall.setTranslateX(side * ROOM_LENGTH / 2);
                yield wall;
            }
            case Y -> {
                Box wall = new Box(ROOM_LENGTH, WALL_THICKNESS, ROOM_LENGTH);
                wall.setTranslateY(side * ROOM_HEIGHT / 2);
                yield wall;
            }
            case Z -> {
                Box wall = new Box(ROOM_LENGTH, ROOM_HEIGHT, WALL_THICKNESS);
                wall.setTranslateZ(side * ROOM_LENGTH / 2);
                yield wall;
            }
        };
        // v1: the picture as diffuse, specular, bump and self-illumination maps on a transparent colour.
        Image image = context.assets().image("images/" + picture + ".jpg");
        box.setMaterial(new PhongMaterial(Color.TRANSPARENT, image, image, image, image));
        return box;
    }
}
