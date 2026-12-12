package net.gazeplay.core.session;

import javafx.application.Platform;
import javafx.geometry.Point2D;
import javafx.beans.property.ReadOnlyDoubleProperty;
import javafx.scene.Node;
import javafx.scene.layout.Pane;
import net.gazeplay.core.gaze.FxGazeService;
import net.gazeplay.core.i18n.BundleTranslations;
import net.gazeplay.core.stats.GazeChannel;
import net.gazeplay.core.stats.GazeTrace;
import net.gazeplay.core.stats.SessionFormat;
import net.gazeplay.core.stats.SessionRecord;
import net.gazeplay.core.stats.StatsPolicy;
import net.gazeplay.core.stats.StatsService;
import net.gazeplay.core.stats.TraceRecorder;
import net.gazeplay.sdk.Assets;
import net.gazeplay.sdk.Audio;
import net.gazeplay.sdk.DwellRegistration;
import net.gazeplay.sdk.DwellSpec;
import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GameDescriptor;
import net.gazeplay.sdk.GameScope;
import net.gazeplay.sdk.GameStats;
import net.gazeplay.sdk.GazeInteractions;
import net.gazeplay.sdk.GazeRegistration;
import net.gazeplay.sdk.NodeGazeHandler;
import net.gazeplay.sdk.NoVariant;
import net.gazeplay.sdk.Settings;
import net.gazeplay.sdk.Translations;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.ref.WeakReference;
import java.lang.reflect.InvocationTargetException;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.SplittableRandom;
import java.util.random.RandomGenerator;

/**
 * One play of one game, in the application's JVM (ADR-0002). Implements the {@link GameContext} seen by the
 * game and releases everything when closed: scope content (animations, listeners, timers, gaze
 * registrations), sounds, cached images and the game's nodes.
 */
public final class GameSession implements GameContext, AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(GameSession.class);
    /** Longest wait for the profile's settings when a v1 folder is looked up (background thread). */
    private static final long V1_FOLDER_TIMEOUT_SECONDS = 10;

    private final GameDescriptor descriptor;
    private final Enum<?> variant;
    private final Settings settings;
    private final FxGazeService gazeService;
    private final Pane root;
    private final Runnable onEnd;
    private final long seed;
    private final DefaultGameScope scope = new DefaultGameScope();
    private final ClasspathAssets assets;
    private final SessionAudio audio;
    private final SessionCaregiver caregiver;
    private final SessionStorage storage;
    private final SessionReport report;
    private Integer variantNumber;
    private String variantFolder;
    /** The v1 folder chosen on the variant screen ({@link net.gazeplay.sdk.UserFolderVariant#legacyFolderSetting()}). */
    private java.nio.file.Path legacyVariantFolder;
    /** Store of the profile, where the v1 settings are read; null: none (tests). */
    private net.gazeplay.core.data.GameDataStore gameData;
    private SessionUserFiles variantFiles;
    private final java.util.Map<String, SessionUserFiles> userFiles = new java.util.HashMap<>();
    /** Reads of the user's files ({@link #userFiles}), created at the first one. */
    private java.util.concurrent.ExecutorService userFilesWorker;
    /** Sounds of the user's files handed to the game, stopped at the end. */
    private final java.util.List<javafx.scene.media.AudioClip> userSounds = new java.util.ArrayList<>();
    private final Translations translations;
    private final SessionStats stats = new SessionStats();
    private final RandomGenerator random;
    private final GazeInteractions gaze = new SessionGaze();
    private final SceneKeyboard keyboard;
    private java.util.Set<javafx.scene.input.KeyCode> reservedKeys = java.util.Set.of();
    private final java.nio.file.Path filesDirectory;
    private final java.util.Map<String, net.gazeplay.core.media.UserImageLibrary> userImages = new java.util.HashMap<>();
    private WeakReference<Game<?>> game = new WeakReference<>(null);
    private Celebration celebration;
    private Runnable onRoundEnd;
    private boolean closed;
    private StatsService statistics;
    private TraceRecorder trace;
    private boolean recordPositions = true;
    private long startNanos;
    private OffsetDateTime startedAt;
    private double areaWidth;
    private double areaHeight;
    private boolean started;

    /**
     * Prepares a session; {@link #start()} instantiates and starts the game.
     *
     * @param root  empty pane, already in the scene, that becomes the game area
     * @param onEnd called (later, on the JavaFX thread) when the game asks to end
     * @param seed  seed of {@link #random()}, recorded for replays
     */
    public GameSession(GameDescriptor descriptor, Enum<?> variant, Settings settings, FxGazeService gazeService,
                       Pane root, Runnable onEnd, long seed) {
        this(descriptor, variant, settings, null, gazeService, root, onEnd, seed);
    }

    /**
     * Prepares a session whose {@link #userImages(String)} read the user's files directory.
     *
     * @param filesDirectory the user's files directory (v1 {@code FILE_DIR}); null: default images only
     */
    public GameSession(GameDescriptor descriptor, Enum<?> variant, Settings settings, java.nio.file.Path filesDirectory,
                       FxGazeService gazeService, Pane root, Runnable onEnd, long seed) {
        this.descriptor = Objects.requireNonNull(descriptor, "descriptor");
        this.variant = Objects.requireNonNull(variant, "variant");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.gazeService = Objects.requireNonNull(gazeService, "gazeService");
        this.root = Objects.requireNonNull(root, "root");
        this.onEnd = Objects.requireNonNull(onEnd, "onEnd");
        this.seed = seed;
        ClassLoader loader = descriptor.type().getClassLoader();
        this.assets = new ClasspathAssets(loader, descriptor.resourceRoots());
        this.audio = new SessionAudio(new ClipAudio(assets, settings.effectsVolume()),
            new MidiNotes(settings.effectsVolume()));
        this.caregiver = new SessionCaregiver(scope, root, () -> !closed);
        this.storage = new SessionStorage(descriptor.id(), () -> !closed);
        this.report = new SessionReport(descriptor, () -> !closed);
        this.translations = BundleTranslations.forGame(loader, settings.locale(), descriptor.resourceRoots());
        this.random = new SplittableRandom(seed);
        this.filesDirectory = filesDirectory;
        this.keyboard = new SceneKeyboard(root, scope, () -> reservedKeys);
    }

    /**
     * The application's quit key ({@code QUIT_KEY}): never delivered to the game by {@link #keyboard()}. Call before
     * {@link #start()}.
     */
    public void setQuitKey(javafx.scene.input.KeyCode quitKey) {
        this.reservedKeys = java.util.Set.of(Objects.requireNonNull(quitKey, "quitKey"));
    }

    /**
     * The number chosen with the variant on the variant screen ({@link net.gazeplay.sdk.NumberedVariant}); ignored
     * when the variant takes none, brought back within its bounds otherwise. Call before {@link #start()}; without
     * it, {@link #variantNumber()} is the default value.
     */
    public void setVariantNumber(int number) {
        this.variantNumber = number;
    }

    /**
     * The user's folder chosen with the variant on the variant screen ({@link net.gazeplay.sdk.UserFolderVariant});
     * ignored when the variant takes none. Call before {@link #start()}; without it, {@link #variantFolder()} is
     * empty.
     *
     * @throws IllegalArgumentException for a name that is not a plain folder name
     */
    public void setVariantFolder(String folder) {
        if (folder != null && !net.gazeplay.sdk.UserFiles.NAME_PATTERN.matcher(folder).matches()) {
            throw new IllegalArgumentException("Invalid folder name: " + folder);
        }
        this.variantFolder = folder;
    }

    /**
     * The v1 folder of the variant ({@link net.gazeplay.sdk.UserFolderVariant#legacyFolderSetting()}) chosen on the
     * variant screen, instead of a folder of the files directory; ignored when the variant takes no folder. Call
     * before {@link #start()}.
     *
     * @throws IllegalArgumentException for a relative path
     */
    public void setLegacyVariantFolder(java.nio.file.Path folder) {
        if (folder != null && !folder.isAbsolute()) {
            throw new IllegalArgumentException("Relative v1 folder");
        }
        this.legacyVariantFolder = folder;
    }

    /** The printers of {@link net.gazeplay.sdk.Caregiver#print} (default: the system's; tests: a scripted one). */
    public void setPrinting(Printing printing) {
        caregiver.setPrinting(printing);
    }

    /** The reports kept in memory when no statistics are recorded in a profile (tests, game harness). */
    public java.util.List<String> reports() {
        return report.reports();
    }

    /**
     * {@code GAZE_DRIVEN_CURSOR}: the clicks are those of a program driving the pointer from the eyes, so
     * {@link net.gazeplay.sdk.Caregiver#onClick} ignores them, as the tiles of the menu do. Call before {@link #start()}.
     */
    public void setClicksIgnored(boolean ignored) {
        caregiver.setClicksIgnored(ignored);
    }

    /** The file dialog of the caregiver (default: the system's dialog; tests: a scripted choice). */
    public void setFileChoice(FileChoice fileChoice) {
        caregiver.setFileChoice(fileChoice);
    }

    /**
     * Where {@link #storage()} keeps the game's data: the profile's store (ADR-0014). Without it, the data live in
     * memory for this session only (tests, game harness). Call before {@link #start()}.
     */
    public void storeGameDataIn(net.gazeplay.core.data.GameDataStore store) {
        storage.setStore(store);
        this.gameData = store;
    }

    /** The application's background music, paused by {@link net.gazeplay.sdk.Audio#pauseBackgroundMusic()}. */
    public void setBackgroundMusic(BackgroundMusic music) {
        audio.setBackgroundMusic(music);
    }

    /** Instantiates the game and calls {@link Game#start}. JavaFX thread. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public void start() {
        Game instance;
        try {
            instance = descriptor.type().getConstructor().newInstance();
        } catch (InstantiationException | IllegalAccessException | InvocationTargetException | NoSuchMethodException e) {
            throw new IllegalStateException("Cannot create game " + descriptor.id(), e);
        }
        game = new WeakReference<>(instance);
        log.info("Starting game {} variant {} seed {}", descriptor.id(), variant, seed);
        startRecording();
        caregiver.started(System.nanoTime());
        instance.start(this, (Enum) variant);
        started = true;
    }

    /**
     * Records this game's statistics (goals, mistakes, gaze and pointer positions) and saves them with
     * {@code statistics} when the session is closed (ADR-0011). Call before {@link #start()}; without it,
     * nothing is recorded (tests, game harness).
     */
    public void recordStatistics(StatsService statistics) {
        recordStatistics(statistics, StatsPolicy.Recording.FULL);
    }

    /**
     * Same as {@link #recordStatistics(StatsService)} with the profile's {@code STATS_RECORDING} (ADR-0012):
     * {@link StatsPolicy.Recording#SUMMARY} records no position (the gaze service is not even asked for them),
     * {@link StatsPolicy.Recording#NONE} records and writes nothing.
     */
    public void recordStatistics(StatsService statistics, StatsPolicy.Recording recording) {
        Objects.requireNonNull(statistics, "statistics");
        Objects.requireNonNull(recording, "recording");
        this.statistics = recording == StatsPolicy.Recording.NONE ? null : statistics;
        report.recordIn(statistics, recording != StatsPolicy.Recording.NONE);
        this.recordPositions = recording.positions();
        if (recording != StatsPolicy.Recording.FULL) {
            log.info("Statistics of {}: {}", descriptor.id(), recording.value());
        }
    }

    private void startRecording() {
        startNanos = System.nanoTime();
        startedAt = OffsetDateTime.now(java.time.ZoneId.systemDefault());
        areaWidth = root.getWidth();
        areaHeight = root.getHeight();
        if (statistics == null || !recordPositions) {
            return;
        }
        TraceRecorder recorder = new TraceRecorder(startNanos);
        trace = recorder;
        // Released with the scope, before the game's nodes are removed.
        scope.add(gazeService.record(root, (channel, sample) -> {
            if (!sample.valid() || root.getWidth() <= 0 || root.getHeight() <= 0) {
                return;
            }
            Point2D local = root.screenToLocal(sample.screenX(), sample.screenY());
            if (local != null) {
                recorder.accept(channel == FxGazeService.Channel.EYE_TRACKER
                        ? GazeChannel.GAZE : GazeChannel.MOUSE,
                    sample.timestampNanos(), local.getX() / root.getWidth(), local.getY() / root.getHeight());
            }
        })::close);
    }

    /** Hands the finished game to the statistics thread; the trace is not touched here afterwards. */
    @SuppressWarnings("FutureReturnValueIgnored") // StatsService.save logs its failures.
    private void saveStatistics() {
        if (statistics == null || !started || (recordPositions && trace == null)) {
            return;
        }
        SessionRecord record = new SessionRecord(
            SessionFormat.VERSION, descriptor.id(), descriptor.legacyName(),
            variant instanceof NoVariant ? "" : variant.name(), seed,
            startedAt, OffsetDateTime.now(java.time.ZoneId.systemDefault()), areaWidth, areaHeight,
            stats.goalsReachedProperty().get(), stats.goalsToReach(), stats.mistakes(),
            stats.durationsBetweenGoals(startNanos), recordPositions ? trace.trace() : GazeTrace.notRecorded());
        trace = null;
        // Saved once only, even if the session were closed twice.
        StatsService target = statistics;
        statistics = null;
        target.save(record);
    }

    /** Weak reference to the game instance, to check in tests that nothing keeps it after {@link #close()}. */
    public WeakReference<Game<?>> gameReference() {
        return game;
    }

    public GameDescriptor descriptor() {
        return descriptor;
    }

    public long seed() {
        return seed;
    }

    @Override
    public Pane root() {
        return root;
    }

    @Override
    public ReadOnlyDoubleProperty widthProperty() {
        return root.widthProperty();
    }

    @Override
    public ReadOnlyDoubleProperty heightProperty() {
        return root.heightProperty();
    }

    @Override
    public GazeInteractions gaze() {
        return gaze;
    }

    @Override
    public net.gazeplay.sdk.Keyboard keyboard() {
        return keyboard;
    }

    @Override
    public Assets assets() {
        return assets;
    }

    @Override
    public Audio audio() {
        return audio;
    }

    @Override
    public net.gazeplay.sdk.UserImages userImages(String folder) {
        return userImages.computeIfAbsent(folder, f -> new net.gazeplay.core.media.UserImageLibrary(
            net.gazeplay.core.media.UserImageFiles.of(filesDirectory, f), random));
    }

    @Override
    public net.gazeplay.sdk.Caregiver caregiver() {
        return caregiver;
    }

    @Override
    public net.gazeplay.sdk.GameStorage storage() {
        return storage;
    }

    @Override
    public int variantNumber() {
        net.gazeplay.sdk.VariantNumber number = GameDescriptor.takesNumber(variant)
            ? descriptor.variantNumber().orElseThrow() : null;
        if (number == null) {
            throw new IllegalStateException("Variant " + variant + " of " + descriptor.id() + " takes no number");
        }
        return variantNumber == null ? number.defaultValue() : number.clamp(variantNumber);
    }

    @Override
    public java.util.Optional<String> variantFolder() {
        if (GameDescriptor.userFolderOf(variant) == null) {
            throw new IllegalStateException("Variant " + variant + " of " + descriptor.id() + " takes no user folder");
        }
        if (legacyVariantFolder != null) {
            return java.util.Optional.of(String.valueOf(legacyVariantFolder.getFileName()));
        }
        return java.util.Optional.ofNullable(variantFolder);
    }

    @Override
    public net.gazeplay.sdk.UserFiles variantFiles() {
        scope.ensureOpen();
        String folder = GameDescriptor.userFolderOf(variant);
        if (folder == null) {
            throw new IllegalStateException("Variant " + variant + " of " + descriptor.id() + " takes no user folder");
        }
        if (variantFiles == null) {
            variantFiles = new SessionUserFiles(variantFolderLookup(folder), settings.effectsVolume(), () -> !closed,
                this::userFilesWorker, userSounds);
        }
        return variantFiles;
    }

    /**
     * Where {@link #variantFiles()} reads, found on the background thread of the user's files: the v1 folder chosen,
     * else the folder of the files directory chosen, else the v1 folder of the setting (command line), else none.
     */
    private java.util.function.Supplier<net.gazeplay.core.files.UserFolders> variantFolderLookup(String folder) {
        java.nio.file.Path legacy = legacyVariantFolder;
        if (legacy != null) {
            return () -> net.gazeplay.core.files.UserFolders.at(legacy);
        }
        String chosen = variantFolder;
        if (chosen != null) {
            java.nio.file.Path files = filesDirectory;
            return () -> files == null ? null : new net.gazeplay.core.files.UserFolders(files, folder).folder(chosen);
        }
        String setting = GameDescriptor.legacyFolderSettingOf(variant);
        net.gazeplay.core.data.GameDataStore store = gameData;
        if (setting == null || store == null) {
            return () -> null;
        }
        return () -> {
            try {
                return store.loadV1Folder(setting).get(V1_FOLDER_TIMEOUT_SECONDS, java.util.concurrent.TimeUnit.SECONDS)
                    .filter(net.gazeplay.core.files.UserFolders::isFolder)
                    .map(net.gazeplay.core.files.UserFolders::at).orElse(null);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return null;
            } catch (java.util.concurrent.ExecutionException | java.util.concurrent.TimeoutException e) {
                log.warn("v1 folder {} not read: {}", setting, e.getClass().getSimpleName());
                return null;
            }
        };
    }

    @Override
    public net.gazeplay.sdk.UserFiles userFiles(String folder) {
        scope.ensureOpen();
        if (folder == null || !net.gazeplay.sdk.UserFolderVariant.FOLDER_PATTERN.matcher(folder).matches()) {
            throw new IllegalArgumentException("Invalid folder name (" + net.gazeplay.sdk.UserFolderVariant.FOLDER_PATTERN
                + "): " + folder);
        }
        return userFiles.computeIfAbsent(folder, f -> new SessionUserFiles(
            filesDirectory == null ? null : new net.gazeplay.core.files.UserFolders(filesDirectory, f),
            settings.effectsVolume(), () -> !closed, this::userFilesWorker, userSounds));
    }

    private java.util.concurrent.ExecutorService userFilesWorker() {
        if (userFilesWorker == null) {
            userFilesWorker = SessionUserFiles.newWorker();
        }
        return userFilesWorker;
    }

    @Override
    public net.gazeplay.sdk.Report report() {
        return report;
    }

    /** Whether the game paused the background music (tests). */
    boolean backgroundMusicPaused() {
        return audio.backgroundMusicPaused();
    }

    @Override
    public Translations translations() {
        return translations;
    }

    @Override
    public Settings settings() {
        return settings;
    }

    @Override
    public GameStats stats() {
        return stats;
    }

    @Override
    public GameScope scope() {
        return scope;
    }

    @Override
    public RandomGenerator random() {
        return random;
    }

    @Override
    public void celebrate(java.time.Duration delay, Runnable then) {
        java.util.Objects.requireNonNull(then, "then");
        scope.ensureOpen();
        if (celebration == null) {
            celebration = new Celebration(root, scope, settings.effectsVolume(), settings.rewardSoundEnabled());
        }
        celebration.play(delay, () -> {
            if (!closed) {
                then.run();
            }
        });
    }

    /**
     * What {@link #endRound()} does once deferred: by default the same as {@link #endGame()}; the application
     * shows its "play again / menu" screen instead.
     */
    public void setOnRoundEnd(Runnable onRoundEnd) {
        this.onRoundEnd = onRoundEnd;
    }

    @Override
    public void endRound() {
        if (!closed) {
            Platform.runLater(() -> {
                if (!closed) {
                    (onRoundEnd != null ? onRoundEnd : onEnd).run();
                }
            });
        }
    }

    @Override
    public void endGame() {
        // Deferred: the game may call this from one of its own callbacks. Ignored once the session is closed,
        // so that a late callback can never end the next game.
        if (!closed) {
            Platform.runLater(() -> {
                if (!closed) {
                    onEnd.run();
                }
            });
        }
    }

    /** Number of resources still held by the scope (0 once closed). */
    public int scopeSize() {
        return scope.size();
    }

    @Override
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        scope.close();
        saveStatistics();
        audio.close();
        caregiver.close();
        SessionUserFiles.stopAll(userSounds);
        if (userFilesWorker != null) {
            userFilesWorker.shutdownNow();
        }
        userFiles.clear();
        assets.clear();
        userImages.values().forEach(net.gazeplay.core.media.UserImageLibrary::close);
        userImages.clear();
        root.getChildren().clear();
        log.info("Game {} closed ({} goals reached / {})", descriptor.id(), stats.goalsReachedProperty().get(),
            stats.goalsToReach());
    }

    private final class SessionGaze implements GazeInteractions {

        /** Nodes with at least one gaze registration of the game, with their number of registrations. */
        private final java.util.IdentityHashMap<Node, Integer> targets = new java.util.IdentityHashMap<>();
        /** Open modal layers, oldest first. */
        private final java.util.List<ModalLayer> modals = new java.util.ArrayList<>();

        /** A layer made modal by {@link #modal}, and the targets it disabled. */
        private static final class ModalLayer {
            private final Node layer;
            private final java.util.Set<Node> disabled =
                java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());

            ModalLayer(Node layer) {
                this.layer = layer;
            }

            /**
             * Whether the layer covers {@code node}: neither in the layer nor one of its ancestors (disabling an
             * ancestor, such as the game area followed by the gaze, would disable the layer itself with it).
             */
            @SuppressWarnings("ReferenceEquality") // the very nodes of the scene graph
            boolean covers(Node node) {
                for (Node parent = node; parent != null; parent = parent.getParent()) {
                    if (parent == layer) {
                        return false;
                    }
                }
                for (Node ancestor = layer.getParent(); ancestor != null; ancestor = ancestor.getParent()) {
                    if (ancestor == node) {
                        return false;
                    }
                }
                return true;
            }

            /** Disables {@code node} if this layer covers it and it is enabled. */
            void disable(Node node) {
                if (covers(node) && !node.isDisable()) {
                    node.setDisable(true);
                    disabled.add(node);
                }
            }
        }

        @Override
        public GazeRegistration modal(Node layer) {
            Objects.requireNonNull(layer, "layer");
            scope.ensureOpen();
            ModalLayer modal = new ModalLayer(layer);
            modals.add(modal);
            new java.util.ArrayList<>(targets.keySet()).forEach(modal::disable);
            Runnable[] release = new Runnable[1];
            release[0] = () -> {
                scope.remove(release[0]);
                if (!modals.remove(modal)) {
                    return;
                }
                for (Node node : modal.disabled) {
                    // Still covered by another open layer: that layer enables it when it closes.
                    java.util.Optional<ModalLayer> other = modals.stream().filter(open -> open.covers(node)).findFirst();
                    if (other.isPresent()) {
                        other.get().disabled.add(node);
                    } else if (node.isDisable()) {
                        node.setDisable(false);
                    }
                }
                modal.disabled.clear();
            };
            scope.add(release[0]);
            return release[0]::run;
        }

        /** A new registration on {@code node}: disabled by the open modal layers that cover it. */
        private void track(Node node) {
            targets.merge(node, 1, Integer::sum);
            for (ModalLayer modal : modals) {
                modal.disable(node);
            }
        }

        private void untrack(Node node) {
            targets.computeIfPresent(node, (key, count) -> count == 1 ? null : count - 1);
        }

        @Override
        public DwellRegistration onDwell(Node node, Runnable action) {
            return onDwell(node, DwellSpec.of(settings.fixationLength()), action);
        }

        @Override
        public DwellRegistration onDwell(Node node, DwellSpec spec, Runnable action) {
            scope.ensureOpen();
            DwellRegistration registration = gazeService.registerDwell(node, spec, action);
            Runnable release = scope(node, registration);
            return new DwellRegistration() {
                @Override
                public javafx.beans.property.ReadOnlyDoubleProperty progressProperty() {
                    return registration.progressProperty();
                }

                @Override
                public void close() {
                    release.run();
                }
            };
        }

        @Override
        public GazeRegistration onGaze(Node node, NodeGazeHandler handler) {
            scope.ensureOpen();
            GazeRegistration registration = gazeService.register(node, handler);
            Runnable release = scope(node, registration);
            return release::run;
        }

        @Override
        public GazeRegistration onGaze(Node node, net.gazeplay.sdk.ChannelGazeHandler handler) {
            scope.ensureOpen();
            GazeRegistration registration = gazeService.register(node, handler);
            Runnable release = scope(node, registration);
            return release::run;
        }

        /**
         * Registers the registration in the scope and returns what closing it does: close it and leave the scope,
         * so that a game registering a new target per round does not make the scope grow for the whole game.
         */
        private Runnable scope(Node node, GazeRegistration registration) {
            track(node);
            boolean[] released = new boolean[1];
            Runnable[] release = new Runnable[1];
            release[0] = () -> {
                scope.remove(release[0]);
                registration.close();
                if (!released[0]) {
                    released[0] = true;
                    untrack(node);
                }
            };
            scope.add(release[0]);
            return release[0];
        }
    }
}
