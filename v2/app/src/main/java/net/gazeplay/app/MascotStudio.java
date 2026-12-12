package net.gazeplay.app;

import javafx.geometry.Bounds;
import javafx.geometry.Insets;
import javafx.geometry.Point2D;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.ColorPicker;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.Background;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;
import net.gazeplay.core.gaze.FxGazeService;
import net.gazeplay.core.i18n.BundleTranslations;
import net.gazeplay.core.session.DefaultGameScope;
import net.gazeplay.core.settings.AppSettings;
import net.gazeplay.core.settings.MascotSettings;
import net.gazeplay.gaze.GazeSample;
import net.gazeplay.sdk.ChannelGazeHandler;
import net.gazeplay.sdk.DwellRegistration;
import net.gazeplay.sdk.DwellSpec;
import net.gazeplay.sdk.GazeInteractions;
import net.gazeplay.sdk.GazeRegistration;
import net.gazeplay.sdk.NodeGazeHandler;
import net.gazeplay.sdk.mascot.Emotion;
import net.gazeplay.sdk.mascot.MascotAnimation;
import net.gazeplay.sdk.mascot.MascotContrast;
import net.gazeplay.sdk.mascot.MascotPalette;
import net.gazeplay.sdk.mascot.MascotPreferences;
import net.gazeplay.sdk.mascot.MascotPreset;
import net.gazeplay.sdk.mascot.MascotRole;
import net.gazeplay.sdk.mascot.MascotView;

import java.time.Duration;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

/**
 * BlooBloop Studio (ADR-0016): the caregiver's screen to try the mascot and choose its look for the profile, opened
 * from the settings. The mascot in large, and controls usable by fixation (the tiles of the menu: button timing,
 * gauge, armed only after the gaze left them, clicks ignored with {@code GAZE_DRIVEN_CURSOR}): the 15 emotions, the
 * 8 colours of the kit and a free colour (hue by steps; a colour picker for the caregiver, by click), the initial
 * palette, light or dark background, size, thick outline, halo, reduced motion, the animations, following the gaze
 * (eye tracker or mouse), reaction to a fixation, saving the preferences of the profile, back.
 * <p>
 * Gaze chain: read only, as the calibration check. Following uses {@link FxGazeService#record}; a fixation on the
 * mascot uses the ordinary registrations of the gaze service (one hover, one fixation). Hovering makes the mascot
 * look at the point; only a complete fixation makes it react. No gaze is never shown as an emotion: the eyes look
 * ahead. Rendering figures (frames per second, frame time) are shown for the validation.
 */
final class MascotStudio {

    /** Groups of controls, one shown at a time (big tiles for the gaze rather than many small ones). */
    enum Section { EMOTIONS, COLOURS, ANIMATIONS, DISPLAY, GAZE, GREETING }

    /** Where the babble of the greeting is played, and how it is released when the studio closes. */
    record Sound(net.gazeplay.sdk.Audio audio, Runnable close) {
    }

    /** Where the followed gaze comes from. */
    enum Source { POINTER, TRACKER }

    /** Side of the mascot at 100 %, in pixels. */
    static final double BASE_SIZE = 300;
    static final double TILE_WIDTH = 150;
    static final double TILE_HEIGHT = 116;
    /** Height of the section tiles (no picture). */
    static final double SECTION_HEIGHT = 76;
    static final Color LIGHT_BACKDROP = Color.web("#F4EFE6");
    static final Color DARK_BACKDROP = Color.web("#141824");
    /** Step of the free colour, degrees of hue. */
    static final double HUE_STEP = 20;
    /** Without a sample for this long, the mascot looks ahead (no gaze is never an emotion). */
    static final Duration GAZE_TIMEOUT = Duration.ofSeconds(1);
    private static final double STAGE_WIDTH = 540;
    private static final double STAGE_HEIGHT = 640;
    /** Largest share of the width of the centre given to the stage. */
    private static final double STAGE_SHARE = 0.45;
    /** Smallest scale of the stage (a mascot still large enough to see). */
    private static final double MIN_STAGE_SCALE = 0.35;
    /** Space between the action bar and the bottom edge of the window (pixels). */
    static final double ACTIONS_MARGIN = 28;
    private static final String SELECTED = "selected";
    private static final String TICK = "✓ ";

    private final BundleTranslations texts;
    private final FxGazeService gaze;
    private final boolean trackerMode;
    private final Duration fixation;
    private final boolean gazeDrivenCursor;
    private final Consumer<Map<String, String>> onSave;
    private final Runnable onBack;
    private final Locale locale;
    private final Sound sound;
    private final double effectsVolume;
    /** {@code USER_NAME} of the profile (personal data: shown, never logged). */
    private final String userName;
    private final DefaultGameScope scope = new DefaultGameScope();
    private DefaultGameScope sectionScope = new DefaultGameScope();
    private final StackPane view = new StackPane();
    private final MascotView mascot = new MascotView();
    private final StackPane stage = new StackPane();
    private final Rectangle stageClip = new Rectangle();
    private final Label status = new Label();
    private final Label contrast = new Label();
    private final Label performance = new Label();
    private final Label saved = new Label();
    private final FlowPane sections = new FlowPane(12, 12);
    private final FlowPane controls = new FlowPane(12, 12);
    private final Map<Section, VBox> sectionTiles = new EnumMap<>(Section.class);
    private final long shownAt = System.nanoTime();

    private Section section;
    private MascotPreferences preferences;
    private boolean darkBackdrop = true;
    private boolean following;
    private Source source;
    private boolean breathing;
    /** The colour picker of the caregiver, while the colours are shown. */
    private ColorPicker picker;
    private GazeRegistration mascotGaze;
    private long lastSample;
    private boolean lookingAhead = true;
    private long frames;
    private long windowStart;
    private double framesPerSecond;
    private double frameMillis;

    /**
     * @param trackerMode whether an eye tracker is in use since start-up (else the mouse)
     * @param onSave      writes the {@code MASCOT_*} keys of the profile
     * @param onBack      leaves the studio (back to the settings)
     */
    MascotStudio(BundleTranslations texts, FxGazeService gaze, AppSettings settings, boolean trackerMode,
                 Sound sound, Consumer<Map<String, String>> onSave, Runnable onBack) {
        this.sound = sound;
        this.effectsVolume = settings.game().effectsVolume();
        this.userName = settings.game().userName();
        this.texts = texts;
        this.gaze = gaze;
        this.trackerMode = trackerMode;
        this.fixation = settings.game().fixationLength();
        this.gazeDrivenCursor = settings.gazeDrivenCursor();
        this.onSave = onSave;
        this.onBack = onBack;
        this.locale = settings.game().locale();
        this.preferences = settings.game().mascot();
        this.source = trackerMode ? Source.TRACKER : Source.POINTER;
        build();
    }

    Node view() {
        return view;
    }

    /** Releases the tiles, the recording, the frame loop and the mascot. Idempotent. */
    void close() {
        sectionScope.close();
        scope.close();
    }

    /** Resources still held (0 once closed; tests). */
    int registeredCount() {
        return scope.size() + sectionScope.size();
    }

    // ------------------------------------------------------------------------------------------------ layout

    private void build() {
        view.setId("mascot-studio");
        view.getStyleClass().add("mascot-studio");
        mascot.setId("mascot-studio-mascot");
        // Always shown here, even when the profile turns it off in the games (the status line says so).
        mascot.apply(preferences, BASE_SIZE, MascotRole.GAME_TARGET);
        mascot.setEmotion(Emotion.HAPPY);
        scope.add(mascot::dispose);
        scope.add(sound.close());

        stage.setId("mascot-studio-stage");
        stage.getStyleClass().add("mascot-stage");
        stageClip.setArcWidth(32);
        stageClip.setArcHeight(32);
        stage.setClip(stageClip);
        // The mascot is drawn at its chosen size and scaled with the stage on a small screen.
        StackPane holder = new StackPane(mascot);
        stage.getChildren().add(holder);
        sizeStage(1);

        Label title = new Label(texts.text("mascot.studio.title"));
        title.getStyleClass().add("screen-title");
        Label hint = new Label(texts.text("mascot.studio.hint"));
        hint.getStyleClass().add("hint");
        hint.setWrapText(true);
        performance.setId("mascot-studio-performance");
        performance.getStyleClass().add("hint");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox heading = new HBox(16, new VBox(4, title, hint), spacer, performance);
        heading.setAlignment(Pos.TOP_LEFT);
        status.setId("mascot-studio-status");
        status.setWrapText(true);
        contrast.setId("mascot-studio-contrast");
        contrast.getStyleClass().add("hint");
        contrast.setWrapText(true);
        VBox top = new VBox(6, heading, status, contrast);
        top.setPadding(new Insets(20, 24, 8, 24));

        for (Section each : Section.values()) {
            VBox tile = tile(scope, "mascot-section-" + each.name(), texts.text("mascot.section." + each.name()),
                () -> showSection(each));
            tile.setMinHeight(SECTION_HEIGHT);
            tile.setPrefHeight(SECTION_HEIGHT);
            tile.setMaxHeight(SECTION_HEIGHT);
            sectionTiles.put(each, tile);
            sections.getChildren().add(tile);
        }
        controls.setId("mascot-studio-controls");
        ScrollPane scroll = new ScrollPane(controls);
        scroll.setFitToWidth(true);
        scroll.getStyleClass().add("menu-scroll");
        VBox.setVgrow(scroll, Priority.ALWAYS);
        scroll.setMinHeight(0);
        VBox right = new VBox(16, sections, scroll);
        right.setMinHeight(0);
        HBox.setHgrow(right, Priority.ALWAYS);
        HBox centre = new HBox(24, stage, right);
        centre.setPadding(new Insets(8, 24, 8, 24));
        // Whatever the screen, the centre takes what the header and the action bar leave, never more: the stage
        // shrinks with it, the controls scroll, and nothing is drawn over the action bar.
        centre.setMinSize(0, 0);
        Rectangle centreClip = new Rectangle();
        centreClip.widthProperty().bind(centre.widthProperty());
        centreClip.heightProperty().bind(centre.heightProperty());
        centre.setClip(centreClip);
        scope.add(centreClip.widthProperty()::unbind);
        scope.add(centreClip.heightProperty()::unbind);
        scope.listen(centre.widthProperty(), (observable, before, now) -> fitStage(centre));
        scope.listen(centre.heightProperty(), (observable, before, now) -> fitStage(centre));

        VBox save = tile(scope, "mascot-save", texts.text("mascot.save"), this::save);
        VBox back = tile(scope, "mascot-back", texts.text("mascot.back"), onBack);
        saved.setId("mascot-studio-saved");
        saved.getStyleClass().add("hint");
        saved.setWrapText(true);
        saved.setMinWidth(0);
        HBox.setHgrow(saved, Priority.ALWAYS);
        // The action bar: always whole in the window, at its own height, above a margin from the bottom edge.
        HBox actions = new HBox(16, save, back, saved);
        actions.setId("mascot-studio-actions");
        actions.getStyleClass().add("studio-actions");
        actions.setAlignment(Pos.CENTER_LEFT);
        actions.setPadding(new Insets(12, 24, ACTIONS_MARGIN, 24));
        actions.setMinHeight(Region.USE_PREF_SIZE);
        top.setMinHeight(Region.USE_PREF_SIZE);

        BorderPane layout = new BorderPane(centre, top, null, actions, null);
        // Never taller than the window (a larger minimum would push the action bar out of it).
        layout.setMinSize(0, 0);
        view.getChildren().add(layout);

        // Read only: what the targets of the application receive is never changed from here.
        GazeRegistration recording = gaze.record(view, this::onSample);
        scope.add(recording::close);
        scope.add(this::unbindMascotGaze);
        scope.everyFrame(this::onFrame);
        scope.listen(mascot.emotionProperty(), (observable, before, now) -> updateStatus());
        applyPreferences();
        showSection(Section.EMOTIONS);
    }

    /**
     * Sizes the stage for the space of {@code centre}: its full size when there is room, smaller on a small screen
     * (at most {@link #STAGE_SHARE} of the width, so that the controls keep room), never below
     * {@link #MIN_STAGE_SCALE}.
     */
    private void fitStage(HBox centre) {
        Insets padding = centre.getPadding();
        double height = centre.getHeight() - padding.getTop() - padding.getBottom();
        double width = (centre.getWidth() - padding.getLeft() - padding.getRight()) * STAGE_SHARE;
        if (height <= 0 || width <= 0) {
            return;
        }
        sizeStage(Math.clamp(Math.min(height / STAGE_HEIGHT, width / STAGE_WIDTH), MIN_STAGE_SCALE, 1));
    }

    private void sizeStage(double scale) {
        double width = STAGE_WIDTH * scale;
        double height = STAGE_HEIGHT * scale;
        stage.setMinSize(width, height);
        stage.setPrefSize(width, height);
        stage.setMaxSize(width, height);
        stageClip.setWidth(width);
        stageClip.setHeight(height);
        Node holder = stage.getChildren().get(0);
        holder.setScaleX(scale);
        holder.setScaleY(scale);
    }

    /** Scale of the stage (1: full size; tests). */
    double stageScale() {
        return stage.getChildren().get(0).getScaleX();
    }

    /** A selection tile of the menu, sized for this screen, its registrations in {@code owner}. */
    private VBox tile(DefaultGameScope owner, String id, String label, Runnable action) {
        VBox tile = SelectionTile.create(gaze, owner, label, null, action, true, fixation, gazeDrivenCursor,
            () -> shownAt);
        tile.setId(id);
        tile.setPrefWidth(TILE_WIDTH);
        tile.setMinHeight(TILE_HEIGHT);
        tile.setPrefHeight(TILE_HEIGHT);
        tile.setMaxHeight(TILE_HEIGHT);
        return tile;
    }

    /** A tile whose label tells its state ({@code "Halo: yes"}); never a colour alone. */
    private static void relabel(VBox tile, String text) {
        tile.getChildren().stream().filter(node -> node.getStyleClass().contains("tile-label"))
            .map(Label.class::cast).findFirst().ifPresent(label -> label.setText(text));
    }

    /** Marks the current choice by a frame and a tick before its name (not by a colour alone). */
    private static void select(VBox tile, boolean selected) {
        tile.getStyleClass().remove(SELECTED);
        if (selected) {
            tile.getStyleClass().add(SELECTED);
        }
        tile.getChildren().stream().filter(node -> node.getStyleClass().contains("tile-label"))
            .map(Label.class::cast).findFirst().ifPresent(label -> {
                String name = label.getText().startsWith(TICK) ? label.getText().substring(TICK.length())
                    : label.getText();
                label.setText(selected ? TICK + name : name);
            });
    }

    private String yesNo(boolean value) {
        return texts.text(value ? "mascot.yes" : "mascot.no");
    }

    /** Shows the controls of {@code chosen}; the tiles of the previous section are released. */
    void showSection(Section chosen) {
        if (chosen == section) {
            return;
        }
        section = chosen;
        sectionScope.close();
        sectionScope = new DefaultGameScope();
        controls.getChildren().clear();
        sectionTiles.forEach((each, tile) -> select(tile, each == chosen));
        switch (chosen) {
            case EMOTIONS -> emotions();
            case COLOURS -> colours();
            case ANIMATIONS -> animations();
            case DISPLAY -> display();
            case GAZE -> gazeControls();
            case GREETING -> greetingControls();
        }
    }

    private void emotions() {
        Map<Emotion, VBox> tiles = new EnumMap<>(Emotion.class);
        for (Emotion emotion : Emotion.values()) {
            VBox tile = tile(sectionScope, "mascot-emotion-" + emotion.name(), emotionName(emotion), () -> {
                mascot.setEmotion(emotion);
                tiles.forEach((each, other) -> select(other, each == emotion));
                updateStatus();
            });
            // A small still BlooBloop of the emotion, in the current colours: recognised without reading.
            MascotView preview = new MascotView();
            preview.setSize(56);
            preview.setReducedMotion(true);
            preview.setEmotion(emotion);
            preview.paletteProperty().bind(mascot.paletteProperty());
            DefaultGameScope owner = sectionScope;
            owner.add(preview::dispose);
            owner.add(preview.paletteProperty()::unbind);
            tile.getChildren().add(0, preview);
            select(tile, emotion == mascot.getEmotion());
            tiles.put(emotion, tile);
            controls.getChildren().add(tile);
        }
    }

    private void colours() {
        for (MascotPreset preset : MascotPreset.values()) {
            VBox tile = tile(sectionScope, "mascot-colour-" + preset.name(), colourName(preset),
                () -> chooseColour(preset.color()));
            Circle swatch = new Circle(18, preset.color());
            swatch.setStroke(MascotPalette.DARK_OUTLINE);
            swatch.setStrokeWidth(3);
            tile.getChildren().add(0, swatch);
            select(tile, preset.hex().equals(preferences.color()));
            controls.getChildren().add(tile);
        }
        controls.getChildren().add(tile(sectionScope, "mascot-hue-minus", texts.text("mascot.colour.hueMinus"),
            () -> chooseColour(stepHue(preferences.bodyColor(), -HUE_STEP))));
        controls.getChildren().add(tile(sectionScope, "mascot-hue-plus", texts.text("mascot.colour.huePlus"),
            () -> chooseColour(stepHue(preferences.bodyColor(), HUE_STEP))));
        controls.getChildren().add(tile(sectionScope, "mascot-initial-palette", texts.text("mascot.colour.initial"),
            () -> chooseColour(MascotPreset.MANGO.color())));
        if (!gazeDrivenCursor) {
            // The caregiver's precise choice, by click only (its window would not close by gaze).
            picker = new ColorPicker(preferences.bodyColor());
            DefaultGameScope owner = sectionScope;
            owner.add(() -> picker = null);
            picker.setId("mascot-colour-picker");
            picker.setOnAction(event -> chooseColour(picker.getValue()));
            Label label = new Label(texts.text("mascot.colour.picker"));
            label.setLabelFor(picker);
            label.getStyleClass().add("hint");
            VBox box = new VBox(8, label, picker);
            box.setAlignment(Pos.CENTER_LEFT);
            box.setPadding(new Insets(12));
            controls.getChildren().add(box);
        }
    }

    /** {@code colour} with its hue turned by {@code degrees}; a grey or white colour gets a vivid one. */
    static Color stepHue(Color colour, double degrees) {
        double saturation = Math.max(colour.getSaturation(), 0.6);
        double brightness = Math.max(colour.getBrightness(), 0.8);
        double hue = colour.getSaturation() < 0.05 ? 0 : colour.getHue();
        return Color.hsb(((hue + degrees) % 360 + 360) % 360, saturation, brightness);
    }

    private void chooseColour(Color colour) {
        preferences = preferences.withColor(colour);
        applyPreferences();
        if (picker != null && !picker.getValue().equals(preferences.bodyColor())) {
            picker.setValue(preferences.bodyColor());
        }
        if (section == Section.COLOURS) {
            // Selection marks of the presets.
            for (MascotPreset preset : MascotPreset.values()) {
                Node tile = controls.lookup("#mascot-colour-" + preset.name());
                if (tile instanceof VBox box) {
                    select(box, preset.hex().equals(preferences.color()));
                }
            }
        }
    }

    private void animations() {
        for (MascotAnimation animation : MascotAnimation.values()) {
            String id = "mascot-animation-" + animation.name();
            switch (animation) {
                case IDLE -> {
                    VBox[] tile = new VBox[1];
                    tile[0] = tile(sectionScope, id, texts.text("mascot.animation.IDLE", yesNo(breathing)), () -> {
                        breathing = !breathing;
                        if (breathing) {
                            mascot.play(MascotAnimation.IDLE);
                        } else {
                            mascot.stopAnimations();
                        }
                        relabel(tile[0], texts.text("mascot.animation.IDLE", yesNo(breathing)));
                    });
                    controls.getChildren().add(tile[0]);
                }
                case POINT -> {
                    VBox[] tile = new VBox[1];
                    tile[0] = tile(sectionScope, id, texts.text("mascot.animation.POINT"), () -> {
                        Bounds bounds = tile[0].localToScene(tile[0].getBoundsInLocal());
                        mascot.pointAt(bounds.getCenterX(), bounds.getCenterY());
                    });
                    controls.getChildren().add(tile[0]);
                }
                default -> controls.getChildren().add(tile(sectionScope, id,
                    texts.text("mascot.animation." + animation.name()), () -> mascot.play(animation)));
            }
        }
        VBox[] blink = new VBox[1];
        blink[0] = tile(sectionScope, "mascot-auto-blink", texts.text("mascot.autoBlink", yesNo(mascot.isAutoBlink())),
            () -> {
                mascot.setAutoBlink(!mascot.isAutoBlink());
                relabel(blink[0], texts.text("mascot.autoBlink", yesNo(mascot.isAutoBlink())));
            });
        controls.getChildren().add(blink[0]);
        controls.getChildren().add(tile(sectionScope, "mascot-stop", texts.text("mascot.stop"), () -> {
            breathing = false;
            mascot.stopAnimations();
            relabel((VBox) controls.lookup("#mascot-animation-IDLE"), texts.text("mascot.animation.IDLE", yesNo(false)));
        }));
    }

    private void display() {
        VBox[] backdrop = new VBox[1];
        backdrop[0] = tile(sectionScope, "mascot-backdrop", backdropText(), () -> {
            darkBackdrop = !darkBackdrop;
            applyPreferences();
            relabel(backdrop[0], backdropText());
        });
        Label size = new Label(texts.text("mascot.size", preferences.sizePercent()));
        size.setId("mascot-size");
        size.setMinWidth(TILE_WIDTH);
        size.setAlignment(Pos.CENTER);
        VBox smaller = tile(sectionScope, "mascot-size-smaller", texts.text("mascot.size.smaller"),
            () -> resize(-MascotPreferences.SIZE_STEP, size));
        VBox larger = tile(sectionScope, "mascot-size-larger", texts.text("mascot.size.larger"),
            () -> resize(MascotPreferences.SIZE_STEP, size));
        VBox[] thick = new VBox[1];
        thick[0] = tile(sectionScope, "mascot-high-contrast", texts.text("mascot.highContrast",
            yesNo(preferences.highContrast())), () -> {
                preferences = preferences.withHighContrast(!preferences.highContrast());
                applyPreferences();
                relabel(thick[0], texts.text("mascot.highContrast", yesNo(preferences.highContrast())));
            });
        VBox[] halo = new VBox[1];
        halo[0] = tile(sectionScope, "mascot-halo", texts.text("mascot.halo", yesNo(preferences.halo())), () -> {
            preferences = preferences.withHalo(!preferences.halo());
            applyPreferences();
            relabel(halo[0], texts.text("mascot.halo", yesNo(preferences.halo())));
        });
        VBox[] still = new VBox[1];
        still[0] = tile(sectionScope, "mascot-reduced-motion", texts.text("mascot.reducedMotion",
            yesNo(preferences.reducedMotion())), () -> {
                preferences = preferences.withReducedMotion(!preferences.reducedMotion());
                if (preferences.reducedMotion()) {
                    breathing = false;
                }
                applyPreferences();
                relabel(still[0], texts.text("mascot.reducedMotion", yesNo(preferences.reducedMotion())));
            });
        VBox[] enabled = new VBox[1];
        enabled[0] = tile(sectionScope, "mascot-enabled", texts.text("mascot.enabled", yesNo(preferences.enabled())),
            () -> {
                preferences = preferences.withEnabled(!preferences.enabled());
                updateStatus();
                relabel(enabled[0], texts.text("mascot.enabled", yesNo(preferences.enabled())));
            });
        controls.getChildren().addAll(backdrop[0], smaller, size, larger, thick[0], halo[0], still[0], enabled[0]);
    }

    private String backdropText() {
        return texts.text("mascot.backdrop", texts.text(darkBackdrop ? "mascot.backdrop.dark" : "mascot.backdrop.light"));
    }

    private void resize(int step, Label label) {
        preferences = preferences.withSizePercent(preferences.sizePercent() + step);
        applyPreferences();
        label.setText(texts.text("mascot.size", preferences.sizePercent()));
    }

    private void gazeControls() {
        VBox[] follow = new VBox[1];
        follow[0] = tile(sectionScope, "mascot-follow", texts.text("mascot.follow", yesNo(following)), () -> {
            following = !following;
            if (!following) {
                lookAhead();
            }
            relabel(follow[0], texts.text("mascot.follow", yesNo(following)));
        });
        VBox[] from = new VBox[1];
        from[0] = tile(sectionScope, "mascot-source", sourceText(), () -> {
            source = source == Source.POINTER ? Source.TRACKER : Source.POINTER;
            lookAhead();
            relabel(from[0], sourceText());
        });
        VBox[] reacts = new VBox[1];
        reacts[0] = tile(sectionScope, "mascot-interactive", texts.text("mascot.interactive",
            yesNo(mascotGaze != null)), () -> {
                if (mascotGaze == null) {
                    bindMascotGaze();
                } else {
                    unbindMascotGaze();
                }
                relabel(reacts[0], texts.text("mascot.interactive", yesNo(mascotGaze != null)));
            });
        Label hint = new Label(texts.text("mascot.gaze.hint"));
        hint.getStyleClass().add("hint");
        hint.setWrapText(true);
        hint.setPrefWidth(3 * TILE_WIDTH);
        hint.setMinHeight(Region.USE_PREF_SIZE);
        controls.getChildren().addAll(follow[0], from[0], reacts[0], hint);
        if (!trackerMode) {
            Label unavailable = new Label(texts.text("mascot.trackerUnavailable"));
            unavailable.setId("mascot-tracker-unavailable");
            unavailable.getStyleClass().add("hint");
            unavailable.setWrapText(true);
            unavailable.setPrefWidth(3 * TILE_WIDTH);
            controls.getChildren().add(unavailable);
        }
    }

    private void greetingControls() {
        VBox greet = tile(sectionScope, "mascot-greet", texts.text("mascot.greet.try"), this::greet);
        VBox[] atStart = new VBox[1];
        atStart[0] = tile(sectionScope, "mascot-greet-at-start", texts.text("mascot.greet.atStart",
            yesNo(preferences.greeting())), () -> {
                preferences = preferences.withGreeting(!preferences.greeting());
                relabel(atStart[0], texts.text("mascot.greet.atStart", yesNo(preferences.greeting())));
            });
        controls.getChildren().addAll(greet, atStart[0]);
        if (!gazeDrivenCursor) {
            // The caregiver types the first name (a click and the keyboard; never by gaze).
            javafx.scene.control.TextField name = new javafx.scene.control.TextField(
                preferences.nameToGreet(userName));
            name.setId("mascot-greet-name");
            name.setPrefColumnCount(16);
            name.setTextFormatter(new javafx.scene.control.TextFormatter<String>(change ->
                MascotPreferences.isName(change.getControlNewText()) ? change : null));
            sectionScope.listen(name.textProperty(),
                (observable, before, now) -> preferences = preferences.withGreetingName(now));
            Label label = new Label(texts.text("mascot.greet.name"));
            label.setLabelFor(name);
            label.getStyleClass().add("hint");
            VBox box = new VBox(8, label, name);
            box.setAlignment(Pos.CENTER_LEFT);
            box.setPadding(new Insets(12));
            controls.getChildren().add(box);
        }
        Label hint = new Label(texts.text("mascot.greet.hint"));
        hint.getStyleClass().add("hint");
        hint.setWrapText(true);
        hint.setPrefWidth(4 * TILE_WIDTH);
        hint.setMinHeight(Region.USE_PREF_SIZE);
        controls.getChildren().add(hint);
    }

    /** BlooBloop greets as at the start of a game: bubble, babble at the effects volume (none at 0). */
    void greet() {
        mascot.say(MascotView.greeting(texts, preferences.nameToGreet(userName)),
            effectsVolume > 0 ? sound.audio() : null, null);
    }

    private String sourceText() {
        return texts.text("mascot.source", texts.text("mascot.source." + source.name()));
    }

    // ------------------------------------------------------------------------------------------------ gaze

    /**
     * The mascot reacts to a complete fixation (gaze or pointer, the user's fixation length) by celebrating;
     * hovering only makes it look. One hover registration and one fixation registration, released when turned off
     * or when the studio closes.
     */
    private void bindMascotGaze() {
        mascotGaze = mascot.bindGaze(new StudioGaze(), DwellSpec.of(fixation),
            () -> mascot.play(MascotAnimation.CELEBRATE));
    }

    private void unbindMascotGaze() {
        if (mascotGaze != null) {
            // Makes the mascot decorative again, eyes at rest.
            mascotGaze.close();
            mascotGaze = null;
        }
    }

    /** Every sample of the chosen source moves the eyes; an invalid one sends them back ahead. */
    private void onSample(FxGazeService.Channel channel, GazeSample sample) {
        if (!following) {
            return;
        }
        Source from = channel == FxGazeService.Channel.EYE_TRACKER ? Source.TRACKER : Source.POINTER;
        if (from != source) {
            return;
        }
        if (!sample.valid()) {
            lookAhead();
            return;
        }
        lastSample = System.nanoTime();
        lookingAhead = false;
        mascot.lookAtScreen(sample.screenX(), sample.screenY());
    }

    private void lookAhead() {
        if (!lookingAhead) {
            lookingAhead = true;
            if (mascotGaze == null) {
                mascot.lookAtCentre();
            }
        }
    }

    private void onFrame(long now) {
        if (following && !lookingAhead && System.nanoTime() - lastSample > GAZE_TIMEOUT.toNanos()) {
            lookAhead();
        }
        // Rendering figures: frames per half second.
        if (windowStart == 0) {
            windowStart = now;
            return;
        }
        frames++;
        long elapsed = now - windowStart;
        if (elapsed >= 500_000_000L) {
            framesPerSecond = frames * 1e9 / elapsed;
            frameMillis = elapsed / 1e6 / frames;
            performance.setText(texts.text("mascot.performance", String.format(locale, "%.0f", framesPerSecond),
                String.format(locale, "%.1f", frameMillis)));
            frames = 0;
            windowStart = now;
        }
    }

    /** Last measured frames per second (tests, screenshots). */
    double framesPerSecond() {
        return framesPerSecond;
    }

    // ------------------------------------------------------------------------------------------------ state

    private void applyPreferences() {
        Color backdrop = darkBackdrop ? DARK_BACKDROP : LIGHT_BACKDROP;
        stage.setBackground(Background.fill(backdrop));
        mascot.setBackdrop(backdrop);
        mascot.setPalette(preferences.palette());
        mascot.setSize(BASE_SIZE * preferences.sizePercent() / 100.0);
        mascot.setHalo(preferences.halo());
        mascot.setHighContrast(preferences.highContrast());
        mascot.setReducedMotion(preferences.reducedMotion());
        if (breathing && !preferences.reducedMotion()) {
            mascot.play(MascotAnimation.IDLE);
        }
        updateStatus();
    }

    private void updateStatus() {
        String colour = MascotPreset.of(preferences.color()).map(this::colourName)
            .orElseGet(() -> texts.text("mascot.colour.free"));
        String text = texts.text("mascot.status", emotionName(mascot.getEmotion()), colour, preferences.color());
        status.setText(preferences.enabled() ? text : text + " · " + texts.text("mascot.status.disabled"));
        Color body = preferences.bodyColor();
        Color outline = mascot.outlineProperty().get();
        Color backdrop = darkBackdrop ? DARK_BACKDROP : LIGHT_BACKDROP;
        double onBody = MascotContrast.ratio(outline, body);
        double silhouette = MascotContrast.silhouette(body, outline, backdrop);
        contrast.setText(texts.text("mascot.contrast",
            texts.text(outline.equals(MascotPalette.DARK_OUTLINE) ? "mascot.outline.dark" : "mascot.outline.light"),
            String.format(locale, "%.1f", onBody), aa(onBody), String.format(locale, "%.1f", silhouette),
            aa(silhouette)));
    }

    private String aa(double ratio) {
        return texts.text(ratio >= MascotContrast.GRAPHICS_AA ? "mascot.aa.pass" : "mascot.aa.fail");
    }

    private String emotionName(Emotion emotion) {
        return texts.text("mascot.emotion." + emotion.name());
    }

    private String colourName(MascotPreset preset) {
        return texts.text("mascot.colour." + preset.name());
    }

    private void save() {
        onSave.accept(MascotSettings.keys(preferences));
        saved.setText(texts.text("mascot.saved"));
    }

    /** The mascot shown (tests). */
    MascotView mascot() {
        return mascot;
    }

    /** The preferences chosen so far (tests). */
    MascotPreferences preferences() {
        return preferences;
    }

    /** Where the centre of the node {@code id} is on the screen (tests). */
    Point2D centreOnScreen(String id) {
        Node node = view.lookup("#" + id);
        Bounds bounds = node.localToScreen(node.getBoundsInLocal());
        return new Point2D(bounds.getCenterX(), bounds.getCenterY());
    }

    /** The gaze interactions of the mascot: the registrations of the gaze service, as a game gets them. */
    private final class StudioGaze implements GazeInteractions {
        @Override
        public DwellRegistration onDwell(Node node, Runnable action) {
            return gaze.registerDwell(node, DwellSpec.of(fixation), action);
        }

        @Override
        public DwellRegistration onDwell(Node node, DwellSpec spec, Runnable action) {
            return gaze.registerDwell(node, spec, action);
        }

        @Override
        public GazeRegistration onGaze(Node node, NodeGazeHandler handler) {
            return gaze.register(node, handler);
        }

        @Override
        public GazeRegistration onGaze(Node node, ChannelGazeHandler handler) {
            return gaze.register(node, handler);
        }

        /** The Studio opens no modal layer: the mascot never calls this. */
        @Override
        public GazeRegistration modal(Node layer) {
            throw new UnsupportedOperationException("no modal layer in BlooBloop Studio");
        }
    }
}
