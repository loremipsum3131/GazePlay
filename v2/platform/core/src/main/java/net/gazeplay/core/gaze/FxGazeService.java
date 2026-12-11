package net.gazeplay.core.gaze;

import javafx.animation.AnimationTimer;
import javafx.beans.property.ReadOnlyDoubleProperty;
import javafx.beans.property.ReadOnlyDoubleWrapper;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.event.EventHandler;
import javafx.geometry.Point2D;
import javafx.scene.Node;
import javafx.scene.input.MouseEvent;
import net.gazeplay.gaze.DwellDetector;
import net.gazeplay.gaze.GazeDispatcher;
import net.gazeplay.gaze.GazeListener;
import net.gazeplay.gaze.GazeSource;
import net.gazeplay.gaze.GazeSourceStatus;
import net.gazeplay.gaze.GazeEventType;
import net.gazeplay.gaze.GazeSample;
import net.gazeplay.gaze.SampleQueue;
import net.gazeplay.gaze.mouse.MouseGazeSource;
import net.gazeplay.sdk.DwellRegistration;
import net.gazeplay.sdk.DwellSpec;
import net.gazeplay.sdk.GazeRegistration;
import net.gazeplay.sdk.NodeGazeHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Connects gaze sources to JavaFX nodes on the JavaFX thread.
 * <p>
 * Two independent channels, as in v1 where nodes received both mouse and gaze events with separate states:
 * <ul>
 *   <li><b>mouse</b> (always on, so that a caregiver can help, and the only channel in {@code mouse_control}
 *       mode, also used by software driving the cursor from the eyes): exactly the v1 mechanism, i.e. the
 *       node's own {@code MOUSE_ENTERED} / {@code MOUSE_MOVED} / {@code MOUSE_EXITED} events. JavaFX picking
 *       therefore applies (topmost node only, invisible and mouse-transparent nodes excluded) and is
 *       re-evaluated every pulse, so a target moving under a still cursor is entered and left as in v1;</li>
 *   <li><b>eye tracker</b> (when configured): samples dispatched once per frame with the GAZE-COMPAT rules.</li>
 * </ul>
 * A fixation listens to both: entering from either starts it, leaving from either resets it, exactly like the
 * v1 {@code ProgressButton} handlers registered for {@code MOUSE_*} and {@code GAZE_*} events.
 */
public final class FxGazeService implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(FxGazeService.class);

    private final GazeSource tracker;
    private final SampleQueue trackerQueue = new SampleQueue();
    private final GazeDispatcher trackerDispatcher = new GazeDispatcher();
    private final List<DwellBinding> dwells = new ArrayList<>();
    private final ReadOnlyObjectWrapper<GazeSourceStatus> trackerStatus =
        new ReadOnlyObjectWrapper<>(this, "trackerStatus", GazeSourceStatus.STOPPED);
    private final AnimationTimer frame = new AnimationTimer() {
        @Override
        public void handle(long now) {
            onFrame(System.nanoTime());
        }
    };
    private int mouseRegistrations;
    private final List<SampleRecording> recordings = new ArrayList<>();
    private GazeSample lastTrackerSample;
    private java.util.concurrent.ExecutorService trackerControl;

    /** How long the gaze and the pointer must stay off a target before {@link #registerDwellArmedAfterLeave} arms it. */
    public static final java.time.Duration ARM_DELAY = java.time.Duration.ofMillis(250);

    /** Creates the service; {@code tracker} is empty in mouse-only mode. */
    public FxGazeService(Optional<GazeSource> tracker) {
        this.tracker = tracker.orElse(null);
    }

    /** Starts the eye tracker and the frame loop. JavaFX thread. */
    public void start() {
        if (tracker != null) {
            tracker.start(trackerQueue);
        }
        frame.start();
    }

    /**
     * Stops reading the eye tracker while another program uses it (a GazePlay 1.x game: in v1, only the game's
     * process read the tracker), or resumes reading it. The pointer keeps working. JavaFX thread; the tracker
     * is stopped and started on a background thread, in call order.
     */
    public void setTrackerSuspended(boolean suspended) {
        if (tracker == null) {
            return;
        }
        if (trackerControl == null) {
            trackerControl = java.util.concurrent.Executors.newSingleThreadExecutor(task -> {
                Thread thread = new Thread(task, "gazeplay-tracker-control");
                thread.setDaemon(true);
                return thread;
            });
        }
        if (suspended) {
            trackerControl.execute(tracker::stop);
        } else {
            trackerControl.execute(() -> tracker.start(trackerQueue));
        }
        // Positions read before the suspension must not survive it.
        lastTrackerSample = null;
        trackerDispatcher.exitAll();
    }

    /** Status of the eye tracker ({@link GazeSourceStatus#STOPPED} in mouse-only mode). */
    public ReadOnlyObjectProperty<GazeSourceStatus> trackerStatusProperty() {
        return trackerStatus.getReadOnlyProperty();
    }

    /**
     * A game callback must never break the gaze loop for the whole session: failures are logged once per
     * registration and the other targets keep working.
     */
    private static GazeListener isolated(GazeListener listener) {
        boolean[] reported = {false};
        return (type, sample) -> {
            try {
                listener.onGaze(type, sample);
            } catch (RuntimeException e) {
                if (!reported[0]) {
                    reported[0] = true;
                    log.error("Error in a gaze handler of the game (further errors of this target are not logged)", e);
                }
            }
        };
    }

    private static Runnable isolated(Runnable action) {
        return () -> {
            try {
                action.run();
            } catch (RuntimeException e) {
                log.error("Error in a fixation action of the game", e);
            }
        };
    }

    /** Raw gaze events of {@code node}, in local coordinates. */
    public GazeRegistration register(Node node, NodeGazeHandler handler) {
        Objects.requireNonNull(handler, "handler");
        GazeListener listener = isolated((type, sample) -> {
            Point2D local = sample.valid() ? node.screenToLocal(sample.screenX(), sample.screenY()) : null;
            handler.handle(type, local == null ? Double.NaN : local.getX(), local == null ? Double.NaN : local.getY());
        });
        return registerBoth(node, listener)::close;
    }

    /** Fixation on {@code node}; {@code action} runs on the JavaFX thread. */
    public DwellRegistration registerDwell(Node node, DwellSpec spec, Runnable action) {
        return registerDwell(node, spec, action, true);
    }

    /**
     * Fixation on {@code node} that is armed only once neither the gaze nor the pointer has been on the node
     * for {@link #ARM_DELAY}: a screen that appears under a still gaze (the gaze that chose the previous screen,
     * or that followed a target until the end of a game) is never selected by itself. Position-based, so slow
     * layouts cannot defeat it; the delay covers a window that appears under a still pointer, whose hover is
     * only known after a few frames.
     */
    public DwellRegistration registerDwellArmedAfterLeave(Node node, DwellSpec spec, Runnable action) {
        return registerDwell(node, spec, action, false);
    }

    private DwellRegistration registerDwell(Node node, DwellSpec spec, Runnable action, boolean armed) {
        DwellDetector detector = new DwellDetector(spec.startDelay(), spec.fixation(), spec.repeat(), isolated(action));
        DwellBinding binding = new DwellBinding(detector, node, armed);
        // Events reach the detector only once the binding is armed.
        binding.registrations = registerBoth(node, (type, sample) -> {
            if (binding.armed) {
                detector.onGaze(type, sample);
            }
        });
        dwells.add(binding);
        return binding;
    }

    private BothRegistrations registerBoth(Node node, GazeListener listener) {
        MouseRegistration mouse = new MouseRegistration(node, listener);
        return new BothRegistrations(mouse, trackerDispatcher.register(new NodeGazeTarget(node), listener));
    }

    /** Where a recorded sample comes from. */
    public enum Channel {
        /** The eye tracker, once per frame. */
        EYE_TRACKER,
        /** The pointer moving over the recorded node (mouse, or a program driving the cursor from the eyes). */
        POINTER
    }

    /** Receives the samples of a recording, on the JavaFX thread. */
    @FunctionalInterface
    public interface SampleListener {
        void onSample(Channel channel, GazeSample sample);
    }

    /**
     * Records the raw positions seen during a game (statistics, ADR-0011): every eye-tracker sample, after it
     * has been dispatched to the targets, and every pointer move over {@code node} (an event filter: moves
     * consumed by the game are seen too). Read only: nothing the listener does changes what the targets
     * receive, and its errors are logged once, never propagated.
     *
     * @return closing it stops the recording
     */
    public GazeRegistration record(Node node, SampleListener listener) {
        Objects.requireNonNull(listener, "listener");
        SampleRecording recording = new SampleRecording(node, listener);
        recordings.add(recording);
        node.addEventFilter(MouseEvent.MOUSE_MOVED, recording.pointer);
        node.addEventFilter(MouseEvent.MOUSE_DRAGGED, recording.pointer);
        return recording::close;
    }

    /** Registered targets and recordings, for leak checks: 0 once every game resource is released. */
    public int registeredCount() {
        return trackerDispatcher.registeredCount() + mouseRegistrations + recordings.size();
    }

    void onFrame(long now) {
        List<GazeSample> samples = trackerQueue.drain();
        for (GazeSample sample : samples) {
            lastTrackerSample = sample;
        }
        trackerDispatcher.dispatchAll(samples);
        if (!recordings.isEmpty() && !samples.isEmpty()) {
            for (SampleRecording recording : new ArrayList<>(recordings)) {
                for (GazeSample sample : samples) {
                    recording.deliver(Channel.EYE_TRACKER, sample);
                }
            }
        }
        for (DwellBinding binding : new ArrayList<>(dwells)) {
            if (!binding.closed && !binding.armed) {
                if (gazeOrPointerOn(binding.node)) {
                    binding.offSince = Long.MIN_VALUE;
                } else if (binding.offSince == Long.MIN_VALUE) {
                    binding.offSince = now;
                } else if (now - binding.offSince >= ARM_DELAY.toNanos()) {
                    binding.armed = true;
                }
            }
            if (!binding.closed) {
                binding.detector.tick(now);
                binding.progress.set(binding.detector.progress(now));
            }
        }
        if (tracker != null && trackerStatus.get() != tracker.status()) {
            trackerStatus.set(tracker.status());
        }
    }

    private boolean gazeOrPointerOn(Node node) {
        GazeSample gazeSample = lastTrackerSample;
        boolean gazeOn = gazeSample != null && gazeSample.valid()
            && new NodeGazeTarget(node).contains(gazeSample.screenX(), gazeSample.screenY());
        return gazeOn || node.isHover();
    }

    @Override
    public void close() {
        frame.stop();
        if (trackerControl != null) {
            trackerControl.shutdown();
        }
        if (tracker != null) {
            // stop() may block while a native call completes: never on the JavaFX thread.
            Thread stopper = new Thread(tracker::stop, "gazeplay-tracker-stop");
            stopper.setDaemon(true);
            stopper.start();
        }
        log.debug("Gaze service closed");
    }

    /** Mouse channel of one node: the node's own mouse events, like the v1 {@code MOUSE_*} filters. */
    private final class MouseRegistration implements AutoCloseable {
        private final Node node;
        private final EventHandler<MouseEvent> entered;
        private final EventHandler<MouseEvent> moved;
        private final EventHandler<MouseEvent> exited;
        private boolean closed;

        private MouseRegistration(Node node, GazeListener listener) {
            this.node = node;
            this.entered = event -> listener.onGaze(GazeEventType.ENTERED, sample(event));
            this.moved = event -> listener.onGaze(GazeEventType.MOVED, sample(event));
            this.exited = event -> listener.onGaze(GazeEventType.EXITED, sample(event));
            node.addEventHandler(MouseEvent.MOUSE_ENTERED, entered);
            node.addEventHandler(MouseEvent.MOUSE_MOVED, moved);
            node.addEventHandler(MouseEvent.MOUSE_DRAGGED, moved);
            node.addEventHandler(MouseEvent.MOUSE_EXITED, exited);
            mouseRegistrations++;
        }

        private static GazeSample sample(MouseEvent event) {
            return GazeSample.at(event.getScreenX(), event.getScreenY(), System.nanoTime(), MouseGazeSource.ID);
        }

        @Override
        public void close() {
            if (!closed) {
                closed = true;
                node.removeEventHandler(MouseEvent.MOUSE_ENTERED, entered);
                node.removeEventHandler(MouseEvent.MOUSE_MOVED, moved);
                node.removeEventHandler(MouseEvent.MOUSE_DRAGGED, moved);
                node.removeEventHandler(MouseEvent.MOUSE_EXITED, exited);
                mouseRegistrations--;
            }
        }
    }

    /** A {@link #record} registration. */
    private final class SampleRecording {
        private final Node node;
        private final SampleListener listener;
        private final EventHandler<MouseEvent> pointer;
        private boolean failed;
        private boolean closed;

        private SampleRecording(Node node, SampleListener listener) {
            this.node = node;
            this.listener = listener;
            this.pointer = event -> deliver(Channel.POINTER,
                GazeSample.at(event.getScreenX(), event.getScreenY(), System.nanoTime(), MouseGazeSource.ID));
        }

        private void deliver(Channel channel, GazeSample sample) {
            if (closed) {
                return;
            }
            try {
                listener.onSample(channel, sample);
            } catch (RuntimeException e) {
                if (!failed) {
                    failed = true;
                    log.error("Error while recording gaze samples (further errors are not logged)", e);
                }
            }
        }

        private void close() {
            if (!closed) {
                closed = true;
                node.removeEventFilter(MouseEvent.MOUSE_MOVED, pointer);
                node.removeEventFilter(MouseEvent.MOUSE_DRAGGED, pointer);
                recordings.remove(this);
            }
        }
    }

    private record BothRegistrations(MouseRegistration mouse, GazeDispatcher.Registration tracker)
        implements AutoCloseable {
        @Override
        public void close() {
            mouse.close();
            tracker.close();
        }
    }

    private final class DwellBinding implements DwellRegistration {
        private final DwellDetector detector;
        private final Node node;
        private final ReadOnlyDoubleWrapper progress = new ReadOnlyDoubleWrapper(this, "progress");
        private BothRegistrations registrations;
        private boolean armed;
        private long offSince = Long.MIN_VALUE;
        private boolean closed;

        private DwellBinding(DwellDetector detector, Node node, boolean armed) {
            this.detector = detector;
            this.node = node;
            this.armed = armed;
        }

        @Override
        public ReadOnlyDoubleProperty progressProperty() {
            return progress.getReadOnlyProperty();
        }

        @Override
        public void close() {
            if (!closed) {
                closed = true;
                registrations.close();
                dwells.remove(this);
                progress.set(0);
            }
        }
    }
}
