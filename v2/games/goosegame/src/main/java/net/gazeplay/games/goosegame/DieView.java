package net.gazeplay.games.goosegame;

import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.MeshView;
import javafx.scene.shape.TriangleMesh;
import javafx.scene.transform.Rotate;
import javafx.util.Duration;
import net.gazeplay.games.goosegame.logic.DieRoll;
import net.gazeplay.sdk.GameContext;

/**
 * A 3D die (v1 {@code DiceRoller}, as in the dice module): a textured cube that spins for 1 s, then squares up in 0.5 s, with the v1
 * mesh, texture, rotations and interpolators. Its two animations are created once and reused at each throw.
 */
final class DieView {

    static final String STYLE_CLASS = "goosegame-die";
    private static final String TEXTURE = "images/dice.png";
    private static final String ROLL_SOUND = "sounds/diceRoll.mp3";
    private static final Duration SPIN = Duration.seconds(1);
    private static final Duration SQUARE_UP = Duration.seconds(0.5);
    private static final Interpolator SPIN_INTERPOLATOR = Interpolator.SPLINE(0.2, 0.6, 0.4, 0.9);

    /** v1 texture coordinates: the faces in a 3 x 3 grid of {@code dice.png}. */
    private static final float[] TEX_COORDS = {0.333f, 0, 0.666f, 0, 0, 0.333f, 0.333f, 0.333f, 0.666f, 0.333f, 1,
        0.333f, 0, 0.666f, 0.333f, 0.666f, 0.666f, 0.666f, 1, 0.666f, 0.333f, 1, 0.666f, 1, 1, 1};
    /** v1 faces (point, texture coordinate) x 3 per triangle, two triangles per side. */
    private static final int[] FACES = {
        // front
        0, 3, 1, 4, 2, 8, 0, 3, 2, 8, 3, 7,
        // right
        1, 4, 5, 5, 6, 9, 1, 4, 6, 9, 2, 8,
        // up
        4, 0, 5, 1, 1, 4, 4, 0, 1, 4, 0, 3,
        // left
        4, 2, 0, 3, 3, 7, 4, 2, 3, 7, 7, 6,
        // back
        5, 8, 4, 9, 7, 12, 5, 8, 7, 12, 6, 11,
        // down
        3, 7, 2, 8, 6, 11, 3, 7, 6, 11, 7, 10};

    private final GameContext context;
    private final MeshView mesh = new MeshView();
    private final Rotate aroundX = new Rotate(0, Rotate.X_AXIS);
    private final Rotate aroundY = new Rotate(0, Rotate.Y_AXIS);
    private final Timeline spin;
    private final Timeline squareUp;

    DieView(GameContext context, float halfEdge) {
        this.context = context;
        float h = halfEdge;
        TriangleMesh triangles = new TriangleMesh();
        triangles.getPoints().addAll(-h, h, -h, h, h, -h, h, -h, -h, -h, -h, -h, -h, h, h, h, h, h, h, -h, h, -h, -h,
            h);
        triangles.getTexCoords().addAll(TEX_COORDS);
        triangles.getFaces().addAll(FACES);
        mesh.setMesh(triangles);

        // v1: the texture lights the die by itself (no light in the scene), black diffuse colour.
        Image texture = context.assets().image(TEXTURE);
        PhongMaterial material = new PhongMaterial();
        material.setSelfIlluminationMap(texture);
        material.setDiffuseColor(Color.BLACK);
        material.setSpecularMap(texture);
        mesh.setMaterial(material);
        mesh.getTransforms().addAll(aroundX, aroundY);
        mesh.getStyleClass().add(STYLE_CLASS);

        spin = context.scope().animate(new Timeline());
        squareUp = context.scope().animate(new Timeline());
        spin.setOnFinished(event -> squareUp.playFromStart());
    }

    MeshView node() {
        return mesh;
    }

    /**
     * Plays a throw from the rest position, with the v1 roll sound.
     *
     * @param onRest run when the die is at rest, or {@code null}
     */
    void play(DieRoll roll, Runnable onRest) {
        squareUp.stop();
        spin.stop();
        aroundX.setAngle(0);
        aroundY.setAngle(0);
        spin.getKeyFrames().setAll(new KeyFrame(SPIN,
            new KeyValue(aroundX.angleProperty(), roll.spinX(), SPIN_INTERPOLATOR),
            new KeyValue(aroundY.angleProperty(), roll.spinY(), SPIN_INTERPOLATOR)));
        squareUp.getKeyFrames().setAll(new KeyFrame(SQUARE_UP,
            new KeyValue(aroundX.angleProperty(), roll.restX(), Interpolator.EASE_OUT),
            new KeyValue(aroundY.angleProperty(), roll.restY(), Interpolator.EASE_OUT)));
        squareUp.setOnFinished(onRest == null ? null : event -> onRest.run());
        spin.playFromStart();
        context.audio().play(ROLL_SOUND);
    }
}
