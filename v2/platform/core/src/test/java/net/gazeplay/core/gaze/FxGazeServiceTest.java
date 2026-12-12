package net.gazeplay.core.gaze;

import javafx.scene.Scene;
import javafx.scene.layout.Pane;
import javafx.scene.shape.Rectangle;
import javafx.stage.Stage;
import net.gazeplay.sdk.DwellRegistration;
import net.gazeplay.sdk.DwellSpec;
import net.gazeplay.sdk.testkit.FxToolkit;
import net.gazeplay.sdk.testkit.ScriptedGazeSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/** End to end on a real JavaFX node: tracker samples to dwell action. */
@Tag("fx")
class FxGazeServiceTest {

    private final ScriptedGazeSource tracker = new ScriptedGazeSource();
    private Stage stage;
    private FxGazeService service;
    private Rectangle target;

    @BeforeEach
    void showTarget() {
        FxToolkit.run(() -> {
            target = new Rectangle(100, 100, 200, 200);
            stage = new Stage();
            stage.setScene(new Scene(new Pane(target), 600, 400));
            stage.show();
            service = new FxGazeService(Optional.of(tracker));
            service.start();
            service.watchPointer(stage.getScene());
        });
    }

    @AfterEach
    void close() {
        // Park the pointer outside the window so the next pointer test starts from a known state.
        FxToolkit.run(() -> new javafx.scene.robot.Robot().mouseMove(stage.getX() + stage.getWidth() + 50,
            stage.getY() + stage.getHeight() + 50));
        FxToolkit.run(() -> {
            service.close();
            stage.close();
        });
    }

    /** Moves the real pointer (one move per call: robot moves are processed asynchronously). */
    private static void movePointer(javafx.scene.Node node, double localX, double localY) throws InterruptedException {
        FxToolkit.run(() -> {
            var point = node.localToScreen(localX, localY);
            new javafx.scene.robot.Robot().mouseMove(point.getX(), point.getY());
        });
        TimeUnit.MILLISECONDS.sleep(150);
    }

    private void lookAtTarget(long millis) throws InterruptedException {
        double[] centre = FxToolkit.call(() -> {
            var bounds = target.localToScreen(target.getBoundsInLocal());
            return new double[] {bounds.getCenterX(), bounds.getCenterY()};
        });
        long end = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(millis);
        while (System.nanoTime() < end) {
            tracker.lookAt(centre[0], centre[1]);
            TimeUnit.MILLISECONDS.sleep(10);
        }
        TimeUnit.MILLISECONDS.sleep(50);
    }

    @Test
    void dwellFiresOnceAfterTheFixationAndIsReleasedOnClose() throws InterruptedException {
        AtomicInteger fired = new AtomicInteger();
        DwellRegistration registration = FxToolkit.call(() ->
            service.registerDwell(target, DwellSpec.of(Duration.ofSeconds(1)), fired::incrementAndGet));

        // Generous margins: frames can be slow with software rendering on CI.
        lookAtTarget(300);
        assertThat(fired).hasValue(0);
        assertThat(FxToolkit.call(() -> registration.progressProperty().get())).isBetween(0.1, 0.9);
        lookAtTarget(1000);
        assertThat(fired).hasValue(1);

        FxToolkit.run(registration::close);
        assertThat(FxToolkit.call(service::registeredCount)).isZero();
    }

    /**
     * Blocking case of the phase 3 review: with a still cursor (software driving the cursor from the eyes),
     * a target moving under it must be entered, popped, left and entered again, as with v1 JavaFX picking.
     */
    @Test
    @Tag("pointer")
    void mouseChannelFollowsTargetsMovingUnderAStillPointer() throws InterruptedException {
        AtomicInteger fired = new AtomicInteger();
        FxToolkit.run(() -> service.registerDwell(target, DwellSpec.of(Duration.ofMillis(300)), fired::incrementAndGet));
        // The target covers x 100..300, y 100..300; once moved to x = 400 it covers the pointer at (480, 200).
        movePointer(target.getParent(), 470, 190);
        movePointer(target.getParent(), 480, 200);
        TimeUnit.MILLISECONDS.sleep(300);
        assertThat(fired).as("pointer outside the target").hasValue(0);

        FxToolkit.run(() -> target.setX(400)); // the target slides under the still pointer
        TimeUnit.MILLISECONDS.sleep(800);
        assertThat(fired).as("target moved under the still pointer").hasValue(1);

        FxToolkit.run(() -> target.setX(0)); // leaves...
        TimeUnit.MILLISECONDS.sleep(300);
        FxToolkit.run(() -> target.setX(400)); // ...and comes back: re-armed
        TimeUnit.MILLISECONDS.sleep(800);
        assertThat(fired).as("left and entered again").hasValue(2);
    }

    /** Sanity check of the test setup: the robot pointer moving onto the target triggers the dwell. */
    @Test
    @Tag("pointer")
    void mouseChannelPointerMovedOntoTheTarget() throws InterruptedException {
        AtomicInteger fired = new AtomicInteger();
        FxToolkit.run(() -> service.registerDwell(target, DwellSpec.of(Duration.ofMillis(200)), fired::incrementAndGet));
        movePointer(target.getParent(), 480, 320);
        movePointer(target, 190, 190);
        movePointer(target, 200, 200);
        TimeUnit.MILLISECONDS.sleep(500);

        assertThat(fired).hasValue(1);
    }

    /**
     * A screen appearing under a still pointer: the tile under it never fills by itself, however late JavaFX
     * reports the hover; once the pointer has moved off and come back, it fills normally.
     */
    @Test
    @Tag("pointer")
    void dwellArmedAfterLeaveIgnoresAStillPointerUntilItMovesOff() throws InterruptedException {
        AtomicInteger fired = new AtomicInteger();
        movePointer(target, 200, 200); // the pointer rests on the target before the screen "appears"
        TimeUnit.MILLISECONDS.sleep(300);
        FxToolkit.run(() -> service.registerDwellArmedAfterLeave(target, DwellSpec.of(Duration.ofMillis(200)),
            fired::incrementAndGet));
        TimeUnit.MILLISECONDS.sleep(1500);
        assertThat(fired).as("still pointer on a new screen").hasValue(0);

        movePointer(target.getParent(), 480, 320); // off the target
        TimeUnit.MILLISECONDS.sleep(100);
        movePointer(target, 190, 190);
        movePointer(target, 200, 200);
        TimeUnit.MILLISECONDS.sleep(600);
        assertThat(fired).as("left and came back").hasValue(1);
    }

    /**
     * A tile built outside a layout pulse (end-of-round screen, back from a click) under a still pointer: at its
     * first frame it is not laid out yet; the still pointer must not arm it (guardian review of da6f1c34b).
     */
    @Test
    @Tag("pointer")
    void dwellArmedAfterLeaveIgnoresAStillPointerOnATileNotLaidOutYet() throws InterruptedException {
        AtomicInteger fired = new AtomicInteger();
        movePointer(target.getParent(), 250, 170);
        movePointer(target.getParent(), 300, 200); // the pointer rests at the centre of the window
        TimeUnit.MILLISECONDS.sleep(500);
        FxToolkit.run(() -> {
            // The screen is replaced, as the end-of-round screen: a centred tile, laid out at the next pulse.
            javafx.scene.layout.Region tile = new javafx.scene.layout.Region();
            tile.setPrefSize(200, 120);
            tile.setMaxSize(200, 120);
            stage.getScene().setRoot(new javafx.scene.layout.StackPane(tile));
            service.registerDwellArmedAfterLeave(tile, DwellSpec.of(Duration.ofMillis(200)), fired::incrementAndGet);
        });
        TimeUnit.MILLISECONDS.sleep(1500);

        assertThat(fired).as("new tile under a still pointer").hasValue(0);
    }

    /** A pointer jumping in one move from outside into a new tile (Eye Control, switch scanning): it fills. */
    @Test
    @Tag("pointer")
    void dwellArmedAfterLeaveAcceptsAPointerJumpingIntoTheTile() throws InterruptedException {
        AtomicInteger fired = new AtomicInteger();
        movePointer(target.getParent(), 480, 320); // known position, off the target
        TimeUnit.MILLISECONDS.sleep(200);
        FxToolkit.run(() -> service.registerDwellArmedAfterLeave(target, DwellSpec.of(Duration.ofMillis(200)),
            fired::incrementAndGet));
        TimeUnit.MILLISECONDS.sleep(200);
        movePointer(target, 200, 200); // a single jump into the target
        TimeUnit.MILLISECONDS.sleep(700);

        assertThat(fired).hasValue(1);
    }

    /** v1 mouse rule (JavaFX picking): a node covered by another one is not entered by the mouse. */
    @Test
    @Tag("pointer")
    void mouseChannelRespectsOcclusion() throws InterruptedException {
        AtomicInteger fired = new AtomicInteger();
        FxToolkit.run(() -> {
            Rectangle cover = new Rectangle(100, 100, 200, 200);
            ((Pane) target.getParent()).getChildren().add(cover);
            service.registerDwell(target, DwellSpec.of(Duration.ofMillis(200)), fired::incrementAndGet);
        });
        movePointer(target.getParent(), 480, 320);
        movePointer(target, 190, 190);
        movePointer(target, 200, 200);
        TimeUnit.MILLISECONDS.sleep(500);

        assertThat(fired).hasValue(0);
    }

    /** A screen appearing under a still gaze is never selected by itself: the gaze must leave and come back. */
    @Test
    void dwellArmedAfterLeaveIgnoresAGazeAlreadyOnTheTarget() throws InterruptedException {
        AtomicInteger fired = new AtomicInteger();
        lookAtTarget(100); // the gaze is already there
        FxToolkit.run(() -> service.registerDwellArmedAfterLeave(target, DwellSpec.of(Duration.ofMillis(200)),
            fired::incrementAndGet));
        lookAtTarget(800);
        assertThat(fired).as("still gaze on a new screen").hasValue(0);

        tracker.lookAt(-5000, -5000);
        TimeUnit.MILLISECONDS.sleep(60);
        lookAtTarget(600);
        assertThat(fired).as("left too briefly: hover of a window under a still pointer").hasValue(0);

        tracker.lookAt(-5000, -5000);
        TimeUnit.MILLISECONDS.sleep(FxGazeService.ARM_DELAY.toMillis() + 150);
        lookAtTarget(600);
        assertThat(fired).as("left and came back").hasValue(1);
    }

    /** v1 rule: the node's own disable flag deactivates it; visibility does not. */
    @Test
    void invisibleNodesStillReceiveTheGazeButDisabledOnesDoNot() throws InterruptedException {
        AtomicInteger fired = new AtomicInteger();
        FxToolkit.run(() -> {
            target.setVisible(false);
            service.registerDwell(target, DwellSpec.of(Duration.ofMillis(100)), fired::incrementAndGet);
        });
        lookAtTarget(250);
        assertThat(fired).hasValue(1);

        FxToolkit.run(() -> target.setDisable(true));
        tracker.lookAt(-5000, -5000);
        TimeUnit.MILLISECONDS.sleep(50);
        lookAtTarget(250);
        assertThat(fired).hasValue(1);
    }

    /** A pointer event as JavaFX delivers it to the node (the real pointer is not moved). */
    private static void firePointer(javafx.scene.Node node, javafx.event.EventType<javafx.scene.input.MouseEvent> type,
                                    double x, double y) {
        FxToolkit.run(() -> {
            var screen = node.localToScreen(x, y);
            javafx.event.Event.fireEvent(node, new javafx.scene.input.MouseEvent(type, x, y, screen.getX(),
                screen.getY(), javafx.scene.input.MouseButton.NONE, 0, false, false, false, false, false, false,
                false, false, false, true, null));
        });
    }

    /**
     * Channel of the events (room, draw): tracker samples come as EYE_TRACKER, pointer events as POINTER, each with
     * its own enter / move / exit sequence, in local coordinates; and the plain handler of the same node receives
     * exactly the same events, without the channel.
     */
    @Test
    void channelHandlerTellsTheEyeTrackerFromThePointerAndChangesNothingElse() throws InterruptedException {
        // The real pointer away from the window: only the events of this test reach the target.
        FxToolkit.run(() -> new javafx.scene.robot.Robot().mouseMove(stage.getX() + stage.getWidth() + 50,
            stage.getY() + stage.getHeight() + 50));
        TimeUnit.MILLISECONDS.sleep(150);
        java.util.List<String> withChannel = new java.util.concurrent.CopyOnWriteArrayList<>();
        java.util.List<String> plain = new java.util.concurrent.CopyOnWriteArrayList<>();
        var registrations = FxToolkit.call(() -> java.util.List.of(
            service.register(target, (net.gazeplay.sdk.ChannelGazeHandler) (channel, type, x, y) ->
                withChannel.add(channel + " " + type + (Double.isNaN(x) ? "" : " " + Math.round(x) + "," + Math.round(y)))),
            service.register(target, (net.gazeplay.sdk.NodeGazeHandler) (type, x, y) ->
                plain.add(type + (Double.isNaN(x) ? "" : " " + Math.round(x) + "," + Math.round(y))))));
        assertThat(FxToolkit.call(service::registeredCount)).isEqualTo(4);

        lookAtTarget(100);
        tracker.lookAt(-5000, -5000);
        TimeUnit.MILLISECONDS.sleep(100);
        assertThat(withChannel).isNotEmpty().allMatch(event -> event.startsWith("EYE_TRACKER "));
        assertThat(withChannel.get(0)).isEqualTo("EYE_TRACKER ENTERED 200,200");
        assertThat(withChannel).contains("EYE_TRACKER MOVED 200,200").last().asString()
            .startsWith("EYE_TRACKER EXITED");
        assertThat(plain).containsExactlyElementsOf(
            withChannel.stream().map(event -> event.substring("EYE_TRACKER ".length())).toList());

        withChannel.clear();
        plain.clear();
        firePointer(target, javafx.scene.input.MouseEvent.MOUSE_ENTERED, 120, 130);
        firePointer(target, javafx.scene.input.MouseEvent.MOUSE_MOVED, 121, 131);
        firePointer(target, javafx.scene.input.MouseEvent.MOUSE_EXITED, 122, 132);
        assertThat(withChannel).containsExactly("POINTER ENTERED 120,130", "POINTER MOVED 121,131",
            "POINTER EXITED 122,132");
        assertThat(plain).containsExactly("ENTERED 120,130", "MOVED 121,131", "EXITED 122,132");

        FxToolkit.run(() -> registrations.forEach(net.gazeplay.sdk.GazeRegistration::close));
        assertThat(FxToolkit.call(service::registeredCount)).isZero();
    }

    /** An error in a channel handler is isolated: the other targets keep receiving the gaze. */
    @Test
    void failingChannelHandlerDoesNotBreakOtherTargets() throws InterruptedException {
        AtomicInteger fired = new AtomicInteger();
        FxToolkit.run(() -> {
            service.register(target, (net.gazeplay.sdk.ChannelGazeHandler) (channel, type, x, y) -> {
                throw new IllegalStateException("game bug");
            });
            service.registerDwell(target, DwellSpec.of(Duration.ofMillis(100)), fired::incrementAndGet);
        });
        lookAtTarget(300);
        assertThat(fired).hasValue(1);
    }
}
