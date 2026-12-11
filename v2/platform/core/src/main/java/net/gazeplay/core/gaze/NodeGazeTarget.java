package net.gazeplay.core.gaze;

import javafx.geometry.Point2D;
import javafx.scene.Node;
import net.gazeplay.gaze.GazeTarget;

import java.util.Objects;

/**
 * A JavaFX node as a gaze target, with the v1 rules (GAZE-COMPAT §2 ter): active unless the node's own
 * {@code disable} flag is set or it is detached from a scene; visibility does not matter; hit test on the
 * node's shape in local coordinates, like v1 {@code AbstractGazeDeviceManager.contains}.
 * <p>
 * One addition (GAZE-COMPAT §2 bis): a point hidden by the clip of an ancestor (scroll pane viewport...) is
 * not on the node, as for the mouse. Otherwise a menu tile scrolled out of view could be selected by a
 * gaze on the title above it.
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
        return local != null && node.contains(local) && !clippedByAncestor(screenX, screenY);
    }

    private boolean clippedByAncestor(double screenX, double screenY) {
        for (Node ancestor = node; ancestor != null; ancestor = ancestor.getParent()) {
            Node clip = ancestor.getClip();
            if (clip != null) {
                Point2D inAncestor = ancestor.screenToLocal(screenX, screenY);
                if (inAncestor == null || !clip.contains(clip.parentToLocal(inAncestor))) {
                    return true;
                }
            }
        }
        return false;
    }
}
