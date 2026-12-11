package net.gazeplay.core.gaze;

import javafx.geometry.Bounds;
import javafx.scene.Scene;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Rectangle;
import javafx.stage.Stage;
import net.gazeplay.sdk.testkit.FxToolkit;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** A tile scrolled out of a scroll pane's viewport must not be selectable by a gaze on what is shown there. */
@Tag("fx")
class NodeGazeTargetClipTest {

    @Test
    void pointsHiddenByTheViewportAreNotOnTheNode() {
        boolean[] results = FxToolkit.call(() -> {
            Rectangle top = new Rectangle(300, 300);
            Rectangle bottom = new Rectangle(300, 300);
            ScrollPane scroll = new ScrollPane(new VBox(top, bottom));
            Stage stage = new Stage();
            stage.setScene(new Scene(scroll, 320, 320));
            stage.show();
            scroll.applyCss();
            scroll.layout();
            NodeGazeTarget bottomTarget = new NodeGazeTarget(bottom);
            // Bottom rectangle is below the viewport: its screen area is outside the window, hidden by the clip.
            Bounds bottomOnScreen = bottom.localToScreen(bottom.getBoundsInLocal());
            boolean hiddenBefore = bottomTarget.contains(bottomOnScreen.getCenterX(), bottomOnScreen.getCenterY());
            scroll.setVvalue(1); // scroll down: now visible
            scroll.layout();
            Bounds visible = bottom.localToScreen(bottom.getBoundsInLocal());
            boolean shownAfter = bottomTarget.contains(visible.getMinX() + 20, visible.getMinY() + 20);
            NodeGazeTarget topTarget = new NodeGazeTarget(top);
            Bounds topNow = top.localToScreen(top.getBoundsInLocal());
            boolean topHidden = topTarget.contains(topNow.getMinX() + 20, topNow.getMinY() + 20);
            stage.close();
            return new boolean[] {hiddenBefore, shownAfter, topHidden};
        });

        assertThat(results[0]).as("scrolled out of view").isFalse();
        assertThat(results[1]).as("scrolled into view").isTrue();
        assertThat(results[2]).as("top tile scrolled out of view").isFalse();
    }
}
