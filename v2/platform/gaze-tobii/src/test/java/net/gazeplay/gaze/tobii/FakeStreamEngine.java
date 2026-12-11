package net.gazeplay.gaze.tobii;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Stream Engine without hardware. Each {@code processCallbacks} delivers the next point of {@link #points},
 * or returns {@link #processResult} when it is not {@link StreamEngine#NO_ERROR}. Fields are read by the
 * reader thread of the source and changed by the test thread: they are volatile.
 */
final class FakeStreamEngine implements StreamEngine {

    /** One gaze point. */
    record Point(boolean valid, float x, float y) {
    }

    /** Produces the next gaze point, or {@code null} for no data during this call. */
    @FunctionalInterface
    interface PointSource {
        Point next();
    }

    volatile List<String> urls = List.of("tobii-ttp://fake");
    volatile PointSource points = () -> null;
    volatile int processResult = NO_ERROR;
    volatile int reconnectResult = NO_ERROR;
    final AtomicInteger openHandles = new AtomicInteger();
    final AtomicInteger apisCreated = new AtomicInteger();
    final AtomicInteger reconnects = new AtomicInteger();

    /** A tracker whose position moves at every call, like a real eye. */
    static PointSource moving() {
        AtomicInteger calls = new AtomicInteger();
        return () -> {
            float step = (calls.incrementAndGet() % 100) / 100f;
            return new Point(true, step, 1 - step);
        };
    }

    @Override
    public String version() {
        return "fake";
    }

    @Override
    public Api createApi() {
        apisCreated.incrementAndGet();
        openHandles.incrementAndGet();
        return new Api() {
            private final List<Device> devices = new ArrayList<>();
            private boolean closed;

            @Override
            public List<String> localDeviceUrls() {
                return urls;
            }

            @Override
            public Device connect(String url, GazePointListener listener) {
                openHandles.incrementAndGet();
                Device device = new Device() {
                    private boolean deviceClosed;

                    @Override
                    public int processCallbacks() {
                        int result = processResult;
                        if (result != NO_ERROR) {
                            return result;
                        }
                        Point point = points.next();
                        if (point != null) {
                            listener.onGazePoint(point.valid(), point.x(), point.y());
                        }
                        return NO_ERROR;
                    }

                    @Override
                    public int reconnect() {
                        reconnects.incrementAndGet();
                        return reconnectResult;
                    }

                    @Override
                    public void close() {
                        if (!deviceClosed) {
                            deviceClosed = true;
                            openHandles.decrementAndGet();
                        }
                    }
                };
                devices.add(device);
                return device;
            }

            @Override
            public void close() {
                if (!closed) {
                    closed = true;
                    devices.forEach(Device::close);
                    openHandles.decrementAndGet();
                }
            }
        };
    }
}
