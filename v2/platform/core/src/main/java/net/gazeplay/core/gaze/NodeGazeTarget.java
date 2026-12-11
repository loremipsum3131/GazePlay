package net.gazeplay.core.gaze;

import javafx.geometry.Point2D;
import javafx.scene.Node;
import net.gazeplay.gaze.GazeTarget;

import java.util.Objects;

/**
 * A JavaFX node as a gaze target, with the v1 rules (GAZE-COMPAT §2 ter): active unless the node's own
 * {@code disable} flag is set or it is detached from a scene; visibility does not matter; hit test on the
 * node's shape in local coordinates, like v1 {@code AbstractGazeDeviceManager.contains}.
 */
public final class NodeGazeTarget implements GazeTarget {

    private final Node node;

    public NodeGazeTarget(Node node) {
        this.node = Objects.requireNonNull(node, "node");
    }

    @Override
    public boolean isActive() {
        return !node.isDisable() && node.getScene() != null;
    }

    @Override
    public boolean contains(double screenX, double screenY) {
        Point2D local = node.screenToLocal(screenX, screenY);
        return local != null && node.contains(local);
    }
}
