package net.gazeplay.sdk.mascot;

import javafx.beans.property.ReadOnlyDoubleProperty;
import javafx.beans.property.ReadOnlyDoubleWrapper;
import javafx.geometry.Bounds;
import javafx.geometry.Point2D;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.shape.Shape;
import net.gazeplay.sdk.ChannelGazeHandler;
import net.gazeplay.sdk.DwellRegistration;
import net.gazeplay.sdk.DwellSpec;
import net.gazeplay.sdk.GazeInteractions;
import net.gazeplay.sdk.GazeRegistration;
import net.gazeplay.sdk.NodeGazeHandler;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The gaze area of an interactive mascot (reserves of the eye-tracker guardian): never cut by PEEK, the only node
 * taking the pointer, given back when the registration closes, never registered for a mascot the profile turned off.
 */
@Tag("fx")
class MascotGazeAreaTest {

    private static final DwellSpec SPEC = DwellSpec.of(Duration.ofSeconds(1));
    private final List<MascotView> views = new ArrayList<>();

    @AfterEach
    void dispose() {
        Fx.run(() -> views.forEach(MascotView::dispose));
    }

    private MascotView inScene() {
        return Fx.call(() -> {
            MascotView view = new MascotView();
            view.setSize(256);
            new Scene(new Group(view), 400, 400);
            views.add(view);
            return view;
        });
    }

    /** Registrations made through it, open or closed. */
    private static final class CountingGaze implements GazeInteractions {
        int open;
        int made;

        private GazeRegistration registration() {
            open++;
            made++;
            boolean[] closed = {false};
            return () -> {
                if (!closed[0]) {
                    closed[0] = true;
                    open--;
                }
            };
        }

        private DwellRegistration dwell() {
            GazeRegistration registration = registration();
            ReadOnlyDoubleWrapper progress = new ReadOnlyDoubleWrapper();
            return new DwellRegistration() {
                @Override
                public ReadOnlyDoubleProperty progressProperty() {
                    return progress.getReadOnlyProperty();
                }

                @Override
                public void close() {
                    registration.close();
                }
            };
        }

        @Override
        public DwellRegistration onDwell(Node node, Runnable action) {
            return dwell();
        }

        @Override
        public DwellRegistration onDwell(Node node, DwellSpec spec, Runnable action) {
            return dwell();
        }

        @Override
        public GazeRegistration onGaze(Node node, NodeGazeHandler handler) {
            return registration();
        }

        @Override
        public GazeRegistration onGaze(Node node, ChannelGazeHandler handler) {
            return registration();
        }

        @Override
        public GazeRegistration modal(Node layer) {
            return registration();
        }
    }

    /** As the gaze engine tests a point: the node's shape, and the clip of every ancestor (NodeGazeTarget). */
    private static boolean onArea(Node area, double localX, double localY) {
        if (!area.contains(localX, localY)) {
            return false;
        }
        Point2D scene = area.localToScene(localX, localY);
        for (Node node = area; node != null; node = node.getParent()) {
            Node clip = node.getClip();
            if (clip != null && !clip.contains(clip.parentToLocal(node.sceneToLocal(scene)))) {
                return false;
            }
        }
        return true;
    }

    @Test
    void peekNeverCutsNorMovesTheGazeArea() throws Exception {
        MascotView view = inScene();
        Fx.run(() -> view.bindGaze(new CountingGaze(), SPEC, () -> { }));
        Bounds before = Fx.call(() -> view.gazeArea().localToScene(view.gazeArea().getBoundsInLocal()));
        Fx.run(() -> view.play(MascotAnimation.PEEK));
        waitFor("the peek running", view::isPlaying);
        for (double y : new double[] {2, 128, 245, 250, 255}) {
            assertThat(Fx.call(() -> onArea(view.gazeArea(), 128, y))).as("bottom band y=%s during PEEK", y).isTrue();
        }
        assertThat(Fx.call(() -> view.gazeArea().localToScene(view.gazeArea().getBoundsInLocal()))).isEqualTo(before);
    }

    @Test
    void onlyTheGazeAreaTakesThePointer() {
        MascotView view = inScene();
        Fx.run(() -> {
            view.bindGaze(new CountingGaze(), SPEC, () -> { });
            assertThat(view.isMouseTransparent()).isFalse();
            assertThat(view.gazeArea().isMouseTransparent()).isFalse();
            for (Shape shape : view.shownShapes().keySet()) {
                assertThat(effectivelyMouseTransparent(shape, view)).as(String.valueOf(shape.getId())).isTrue();
            }
        });
    }

    private static boolean effectivelyMouseTransparent(Node node, Node top) {
        for (Node each = node; each != null && !each.equals(top); each = each.getParent()) {
            if (each.isMouseTransparent()) {
                return true;
            }
        }
        return top.isMouseTransparent();
    }

    @Test
    void closingTheRegistrationMakesTheMascotDecorativeAgain() {
        MascotView view = inScene();
        CountingGaze gaze = new CountingGaze();
        Fx.run(() -> {
            GazeRegistration registration = view.bindGaze(gaze, SPEC, () -> { });
            assertThat(gaze.open).isEqualTo(2);
            view.lookAtLocal(new Point2D(0, 0));
            registration.close();
            registration.close();
            assertThat(gaze.open).isZero();
            assertThat(view.interactiveProperty().get()).isFalse();
            assertThat(view.isMouseTransparent()).isTrue();
            assertThat(view.gazeArea().getScene()).isNull();
            view.settle();
            assertThat(view.pupilOffset(true).orElseThrow()).isEqualTo(Point2D.ZERO);
        });
    }

    @Test
    void aCompanionTurnedOffByTheProfileIsNeverATargetUnlessItIsTheGame() {
        MascotPreferences off = MascotPreferences.DEFAULT.withEnabled(false);
        MascotView companion = inScene();
        MascotView target = inScene();
        CountingGaze gaze = new CountingGaze();
        Fx.run(() -> {
            companion.apply(off, 200);
            assertThat(companion.isTurnedOff()).isTrue();
            assertThat(companion.isVisible()).isFalse();
            companion.bindGaze(gaze, SPEC, () -> { }).close();
            assertThat(gaze.made).as("nothing registered for a hidden companion").isZero();
            assertThat(companion.interactiveProperty().get()).isFalse();
            assertThat(companion.isMouseTransparent()).isTrue();

            target.apply(off, 200, MascotRole.GAME_TARGET);
            assertThat(target.isTurnedOff()).isFalse();
            assertThat(target.isVisible()).isTrue();
            target.bindGaze(gaze, SPEC, () -> { });
            assertThat(gaze.open).isEqualTo(2);
        });
    }

    private static void waitFor(String what, BooleanSupplier condition) throws InterruptedException {
        long end = System.nanoTime() + 5_000_000_000L;
        while (!Fx.call(condition::getAsBoolean)) {
            assertThat(System.nanoTime()).as("waiting for " + what).isLessThan(end);
            Thread.sleep(15);
        }
    }
}
