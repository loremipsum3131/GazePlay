package net.gazeplay.gaze.tobii;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemoryLayout;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.StructLayout;
import java.lang.foreign.SymbolLookup;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.concurrent.atomic.AtomicInteger;

import static java.lang.foreign.MemoryLayout.PathElement.groupElement;
import static java.lang.foreign.ValueLayout.ADDRESS;
import static java.lang.foreign.ValueLayout.JAVA_FLOAT;
import static java.lang.foreign.ValueLayout.JAVA_INT;
import static java.lang.foreign.ValueLayout.JAVA_LONG;

/**
 * Tobii Stream Engine called through the Foreign Function and Memory API.
 * <p>
 * C signatures (Stream Engine 2.x and 3.x, the versions shipped with the JNI bridge; checked against the
 * calls made by {@code tobii_jni_stream_engine} on Linux and Windows, see GAZE-COMPAT §4 ter):
 * <pre>
 * tobii_error_t tobii_get_api_version(tobii_version_t* version);
 * tobii_error_t tobii_api_create(tobii_api_t** api, tobii_custom_alloc_t const* alloc, tobii_custom_log_t const* log);
 * tobii_error_t tobii_api_destroy(tobii_api_t* api);
 * tobii_error_t tobii_enumerate_local_device_urls(tobii_api_t* api, tobii_device_url_receiver_t receiver, void* user_data);
 * tobii_error_t tobii_device_create(tobii_api_t* api, char const* url, tobii_device_t** device);
 * tobii_error_t tobii_device_destroy(tobii_device_t* device);
 * tobii_error_t tobii_device_process_callbacks(tobii_device_t* device);
 * tobii_error_t tobii_device_reconnect(tobii_device_t* device);
 * tobii_error_t tobii_gaze_point_subscribe(tobii_device_t* device, tobii_gaze_point_callback_t callback, void* user_data);
 * tobii_error_t tobii_gaze_point_unsubscribe(tobii_device_t* device);
 * char const*   tobii_error_message(tobii_error_t error);
 * typedef void (*tobii_device_url_receiver_t)(char const* url, void* user_data);
 * typedef void (*tobii_gaze_point_callback_t)(tobii_gaze_point_t const* gaze_point, void* user_data);
 * typedef struct { int64_t timestamp_us; tobii_validity_t validity; float position_xy[2]; } tobii_gaze_point_t;
 * </pre>
 * Stream Engine 4.0 added a {@code field_of_use} parameter to {@code tobii_device_create}: any version other
 * than 2.x or 3.x is refused instead of being called with a wrong signature.
 * <p>
 * The library stays loaded until the JVM exits ({@link Arena#global()}): unloading it while one of its
 * internal threads may still run would crash the process. Everything else (API and device handles, callback
 * stubs, memory) belongs to confined arenas closed by {@link Api#close()} and {@link Device#close()}.
 */
@SuppressWarnings("restricted") // FFM: loading the library, linking functions, reading native pointers
final class FfmStreamEngine implements StreamEngine {

    private static final Logger log = LoggerFactory.getLogger(FfmStreamEngine.class);

    /** {@code tobii_gaze_point_t}. */
    static final StructLayout GAZE_POINT = MemoryLayout.structLayout(
        JAVA_LONG.withName("timestamp_us"),
        JAVA_INT.withName("validity"),
        MemoryLayout.sequenceLayout(2, JAVA_FLOAT).withName("position_xy"),
        MemoryLayout.paddingLayout(4)).withName("tobii_gaze_point_t");
    static final long VALIDITY_OFFSET = GAZE_POINT.byteOffset(groupElement("validity"));
    static final long POSITION_OFFSET = GAZE_POINT.byteOffset(groupElement("position_xy"));
    /** {@code TOBII_VALIDITY_VALID}. */
    static final int VALIDITY_VALID = 1;

    /** {@code tobii_version_t}. */
    private static final StructLayout VERSION = MemoryLayout.structLayout(
        JAVA_INT.withName("major"), JAVA_INT.withName("minor"), JAVA_INT.withName("revision"),
        JAVA_INT.withName("build"));

    private static final FunctionDescriptor CALLBACK = FunctionDescriptor.ofVoid(ADDRESS, ADDRESS);
    private static final FunctionDescriptor ONE_POINTER = FunctionDescriptor.of(JAVA_INT, ADDRESS);
    private static final FunctionDescriptor THREE_POINTERS = FunctionDescriptor.of(JAVA_INT, ADDRESS, ADDRESS, ADDRESS);
    private static final MethodHandle RECEIVE_URL;
    private static final MethodHandle RECEIVE_GAZE_POINT;

    static {
        try {
            MethodHandles.Lookup lookup = MethodHandles.lookup();
            RECEIVE_URL = lookup.findStatic(FfmStreamEngine.class, "receiveUrl",
                MethodType.methodType(void.class, List.class, MemorySegment.class, MemorySegment.class));
            RECEIVE_GAZE_POINT = lookup.findStatic(FfmStreamEngine.class, "receiveGazePoint",
                MethodType.methodType(void.class, GazePointListener.class, MemorySegment.class, MemorySegment.class));
        } catch (ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    private final Linker linker = Linker.nativeLinker();
    private final MethodHandle apiCreate;
    private final MethodHandle apiDestroy;
    private final MethodHandle enumerateLocalDeviceUrls;
    private final MethodHandle deviceCreate;
    private final MethodHandle deviceDestroy;
    private final MethodHandle processCallbacks;
    private final MethodHandle deviceReconnect;
    private final MethodHandle gazePointSubscribe;
    private final MethodHandle gazePointUnsubscribe;
    private final MethodHandle errorMessage;
    private final String version;
    /** API and device handles not closed yet (leak checks in tests). */
    private final AtomicInteger openHandles = new AtomicInteger();

    private FfmStreamEngine(SymbolLookup symbols) throws StreamEngineException {
        apiCreate = link(symbols, "tobii_api_create", THREE_POINTERS);
        apiDestroy = link(symbols, "tobii_api_destroy", ONE_POINTER);
        enumerateLocalDeviceUrls = link(symbols, "tobii_enumerate_local_device_urls", THREE_POINTERS);
        deviceCreate = link(symbols, "tobii_device_create", THREE_POINTERS);
        deviceDestroy = link(symbols, "tobii_device_destroy", ONE_POINTER);
        processCallbacks = link(symbols, "tobii_device_process_callbacks", ONE_POINTER);
        deviceReconnect = link(symbols, "tobii_device_reconnect", ONE_POINTER);
        gazePointSubscribe = link(symbols, "tobii_gaze_point_subscribe", THREE_POINTERS);
        gazePointUnsubscribe = link(symbols, "tobii_gaze_point_unsubscribe", ONE_POINTER);
        errorMessage = link(symbols, "tobii_error_message", FunctionDescriptor.of(ADDRESS, JAVA_INT));
        MethodHandle getApiVersion = link(symbols, "tobii_get_api_version", ONE_POINTER);
        try (Arena arena = Arena.ofConfined()) {
            MemorySegment value = arena.allocate(VERSION);
            check(call(getApiVersion, value), "tobii_get_api_version");
            int major = value.get(JAVA_INT, 0);
            version = major + "." + value.get(JAVA_INT, 4) + "." + value.get(JAVA_INT, 8) + "." + value.get(JAVA_INT, 12);
            if (major != 2 && major != 3) {
                throw new StreamEngineException("Unsupported Stream Engine version " + version
                    + " (the FFM binding is written for 2.x and 3.x)", -1);
            }
        }
    }

    /** Loads the library at {@code library} (an absolute path, checked beforehand) and links its functions. */
    static FfmStreamEngine load(Path library) throws StreamEngineException {
        if (!library.isAbsolute()) {
            throw new StreamEngineException("Refusing to load a library from a relative path: " + library, -1);
        }
        try {
            return new FfmStreamEngine(SymbolLookup.libraryLookup(library, Arena.global()));
        } catch (IllegalArgumentException | IllegalCallerException e) {
            throw new StreamEngineException("Cannot load " + library, e);
        }
    }

    private MethodHandle link(SymbolLookup symbols, String name, FunctionDescriptor descriptor)
        throws StreamEngineException {
        try {
            return linker.downcallHandle(symbols.findOrThrow(name), descriptor);
        } catch (NoSuchElementException e) {
            throw new StreamEngineException("Stream Engine function " + name + " not found", e);
        }
    }

    @Override
    public String version() {
        return version;
    }

    /** API and device handles not closed yet. */
    int openHandles() {
        return openHandles.get();
    }

    @Override
    @SuppressWarnings("MustBeClosedChecker") // the arena is owned, then closed, by the returned Api
    public Api createApi() throws StreamEngineException {
        Arena arena = Arena.ofConfined();
        try {
            MemorySegment out = arena.allocate(ADDRESS);
            check(call(apiCreate, out, MemorySegment.NULL, MemorySegment.NULL), "tobii_api_create");
            openHandles.incrementAndGet();
            return new FfmApi(arena, out.get(ADDRESS, 0));
        } catch (StreamEngineException | RuntimeException e) {
            arena.close();
            throw e;
        }
    }

    private final class FfmApi implements Api {

        private final Arena arena;
        private final MemorySegment api;
        private final List<FfmDevice> devices = new ArrayList<>();
        private boolean closed;

        FfmApi(Arena arena, MemorySegment api) {
            this.arena = arena;
            this.api = api;
        }

        @Override
        public List<String> localDeviceUrls() throws StreamEngineException {
            List<String> urls = new ArrayList<>();
            try (Arena call = Arena.ofConfined()) {
                MemorySegment receiver = linker.upcallStub(RECEIVE_URL.bindTo(urls), CALLBACK, call);
                check(call(enumerateLocalDeviceUrls, api, receiver, MemorySegment.NULL),
                    "tobii_enumerate_local_device_urls");
            }
            return List.copyOf(urls);
        }

        @Override
        @SuppressWarnings("MustBeClosedChecker") // the arena is owned, then closed, by the returned Device
        public Device connect(String url, GazePointListener listener) throws StreamEngineException {
            Arena deviceArena = Arena.ofConfined();
            MemorySegment device = MemorySegment.NULL;
            try {
                MemorySegment out = deviceArena.allocate(ADDRESS);
                check(call(deviceCreate, api, deviceArena.allocateFrom(url), out), "tobii_device_create");
                device = out.get(ADDRESS, 0);
                // The stub lives as long as the device: Stream Engine calls it until the device is destroyed.
                MemorySegment callback = linker.upcallStub(RECEIVE_GAZE_POINT.bindTo(listener), CALLBACK, deviceArena);
                check(call(gazePointSubscribe, device, callback, MemorySegment.NULL), "tobii_gaze_point_subscribe");
                FfmDevice opened = new FfmDevice(this, deviceArena, device);
                devices.add(opened);
                openHandles.incrementAndGet();
                return opened;
            } catch (StreamEngineException | RuntimeException e) {
                if (!device.equals(MemorySegment.NULL)) {
                    call(deviceDestroy, device);
                }
                deviceArena.close();
                throw e;
            }
        }

        @Override
        public void close() {
            if (closed) {
                return;
            }
            closed = true;
            for (FfmDevice device : List.copyOf(devices)) {
                device.close();
            }
            int error = call(apiDestroy, api);
            if (error != NO_ERROR) {
                log.warn("tobii_api_destroy failed: {}", describe(error));
            }
            arena.close();
            openHandles.decrementAndGet();
        }
    }

    private final class FfmDevice implements Device {

        private final FfmApi owner;
        private final Arena arena;
        private final MemorySegment device;
        private boolean closed;

        FfmDevice(FfmApi owner, Arena arena, MemorySegment device) {
            this.owner = owner;
            this.arena = arena;
            this.device = device;
        }

        @Override
        public int processCallbacks() {
            return call(processCallbacks, device);
        }

        @Override
        public int reconnect() {
            return call(deviceReconnect, device);
        }

        @Override
        public void close() {
            if (closed) {
                return;
            }
            closed = true;
            int error = call(gazePointUnsubscribe, device);
            if (error != NO_ERROR) {
                log.debug("tobii_gaze_point_unsubscribe: {}", describe(error));
            }
            error = call(deviceDestroy, device);
            if (error != NO_ERROR) {
                log.warn("tobii_device_destroy failed: {}", describe(error));
            }
            // Only now: Stream Engine no longer calls the stub allocated in this arena.
            arena.close();
            owner.devices.remove(this);
            openHandles.decrementAndGet();
        }
    }

    /** {@code tobii_device_url_receiver_t}. Called through {@link #RECEIVE_URL}. An exception must never reach native code: it would end the JVM. */
    @SuppressWarnings({"UnusedMethod", "UnusedVariable"}) // upcall target: signature fixed by the C callback
    private static void receiveUrl(List<String> urls, MemorySegment url, MemorySegment userData) {
        try {
            urls.add(url.reinterpret(Long.MAX_VALUE).getString(0));
        } catch (Throwable e) { // an upcall that throws terminates the JVM
            log.error("Cannot read a Tobii device URL", e);
        }
    }

    /** {@code tobii_gaze_point_callback_t}. Called through {@link #RECEIVE_GAZE_POINT}. An exception must never reach native code: it would end the JVM. */
    @SuppressWarnings({"UnusedMethod", "UnusedVariable"}) // upcall target: signature fixed by the C callback
    private static void receiveGazePoint(GazePointListener listener, MemorySegment point, MemorySegment userData) {
        try {
            readGazePoint(point.reinterpret(GAZE_POINT.byteSize()), listener);
        } catch (Throwable e) { // an upcall that throws terminates the JVM
            log.error("Cannot handle a Tobii gaze point", e);
        }
    }

    /** Reads a {@code tobii_gaze_point_t} (timestamp ignored: samples are stamped with {@link System#nanoTime()}). */
    static void readGazePoint(MemorySegment point, GazePointListener listener) {
        listener.onGazePoint(point.get(JAVA_INT, VALIDITY_OFFSET) == VALIDITY_VALID,
            point.get(JAVA_FLOAT, POSITION_OFFSET), point.get(JAVA_FLOAT, POSITION_OFFSET + JAVA_FLOAT.byteSize()));
    }

    private String describe(int error) {
        try {
            MemorySegment message = (MemorySegment) errorMessage.invokeExact(error);
            return message.equals(MemorySegment.NULL) ? "error " + error
                : message.reinterpret(Long.MAX_VALUE).getString(0) + " (" + error + ")";
        } catch (Throwable e) { // invokeExact declares Throwable; a downcall does not throw
            return "error " + error;
        }
    }

    private void check(int error, String function) throws StreamEngineException {
        if (error != NO_ERROR) {
            throw new StreamEngineException(function + " failed: " + describe(error), error);
        }
    }

    private static int call(MethodHandle function, MemorySegment argument) {
        try {
            return (int) function.invokeExact(argument);
        } catch (RuntimeException | Error e) {
            throw e;
        } catch (Throwable e) {
            throw new IllegalStateException(e);
        }
    }

    private static int call(MethodHandle function, MemorySegment first, MemorySegment second, MemorySegment third) {
        try {
            return (int) function.invokeExact(first, second, third);
        } catch (RuntimeException | Error e) {
            throw e;
        } catch (Throwable e) {
            throw new IllegalStateException(e);
        }
    }
}
