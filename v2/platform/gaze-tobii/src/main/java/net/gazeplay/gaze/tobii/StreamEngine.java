package net.gazeplay.gaze.tobii;

import java.util.List;

/**
 * The part of the Tobii Stream Engine C API used by {@link TobiiFfmGazeSource}. Separated from the FFM
 * binding ({@link FfmStreamEngine}) so that the source can be tested with a fake device.
 * <p>
 * Every object is used by one thread only, the source's reader thread, which also receives the gaze
 * callbacks (Stream Engine calls them from {@code tobii_device_process_callbacks}).
 */
interface StreamEngine {

    /** {@code TOBII_ERROR_NO_ERROR}. */
    int NO_ERROR = 0;
    /** {@code TOBII_ERROR_CONNECTION_FAILED}: the tracker was unplugged or its service stopped. */
    int ERROR_CONNECTION_FAILED = 5;
    /** {@code TOBII_ERROR_TIMED_OUT}. */
    int ERROR_TIMED_OUT = 6;
    /** {@code TOBII_ERROR_CONNECTION_FAILED_DRIVER}. */
    int ERROR_CONNECTION_FAILED_DRIVER = 18;

    /** Stream Engine version, for the logs. */
    String version();

    /** {@code tobii_api_create}. The returned instance must be closed by the thread that created it. */
    Api createApi() throws StreamEngineException;

    /** A {@code tobii_api_t}. */
    interface Api extends AutoCloseable {

        /** {@code tobii_enumerate_local_device_urls}: URLs of the trackers connected to this computer. */
        List<String> localDeviceUrls() throws StreamEngineException;

        /**
         * {@code tobii_device_create} then {@code tobii_gaze_point_subscribe}. The returned device must be
         * closed before this API.
         */
        Device connect(String url, GazePointListener listener) throws StreamEngineException;

        /** Closes the devices still open, then {@code tobii_api_destroy}; frees the native memory. */
        @Override
        void close();
    }

    /** A {@code tobii_device_t} subscribed to the gaze point stream. */
    interface Device extends AutoCloseable {

        /**
         * {@code tobii_device_process_callbacks}: delivers the data received since the previous call to the
         * listener, on the calling thread. Does not wait for data.
         *
         * @return a Stream Engine error code
         */
        int processCallbacks();

        /** {@code tobii_device_reconnect}, after {@link #ERROR_CONNECTION_FAILED}; returns an error code. */
        int reconnect();

        /** {@code tobii_gaze_point_unsubscribe} then {@code tobii_device_destroy}; frees the native memory. */
        @Override
        void close();
    }

    /** One {@code tobii_gaze_point_t}. */
    @FunctionalInterface
    interface GazePointListener {

        /**
         * Receives one gaze point.
         *
         * @param valid {@code validity == TOBII_VALIDITY_VALID}
         * @param x     horizontal position as a ratio of the display area (0 = left, 1 = right)
         * @param y     vertical position as a ratio of the display area (0 = top, 1 = bottom)
         */
        void onGazePoint(boolean valid, float x, float y);
    }
}
