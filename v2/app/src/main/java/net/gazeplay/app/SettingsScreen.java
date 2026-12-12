package net.gazeplay.app;

import javafx.geometry.HPos;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ChoiceBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Spinner;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.util.StringConverter;
import net.gazeplay.core.i18n.BundleTranslations;
import net.gazeplay.core.settings.AppSettings;
import net.gazeplay.core.settings.HiddenGames;
import net.gazeplay.core.settings.LegacySettingsReader;
import net.gazeplay.core.settings.SettingKeys;
import net.gazeplay.core.stats.StatsPolicy;
import net.gazeplay.sdk.BackgroundStyle;
import net.gazeplay.sdk.Settings;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Consumer;

/**
 * Settings of the profile in use (v1 {@code ConfigurationContext}, the settings players need most): language,
 * eye tracker, fixation length, animation speed, volumes, background, gauge colour and size,
 * {@code GAZE_DRIVEN_CURSOR}, the games shown on the home screen ({@code HIDDEN_GAMES}), and what the statistics keep ({@code STATS_RECORDING}, {@code STATS_RETENTION_DAYS},
 * ADR-0012). The mascot preferences ({@code MASCOT_*}, ADR-0016) are chosen in BlooBloop Studio, opened from here. Values are read from and written to the profile's v1 file, in the v1 format.
 * <p>
 * Meant for the caregiver: controls work with the mouse and keyboard, and the screen is reached by a
 * click-only tile. Changes apply to the next game launched; a new eye tracker needs a restart, which the
 * screen says.
 */
final class SettingsScreen {

    /** v1 languages ({@code Languages}, {@code CustomLocale}): {@code LANGUAGE} code, {@code COUNTRY}, native name. */
    record Language(String code, String country, String name) {

        Map<String, String> keys() {
            return Map.of(SettingKeys.LANGUAGE, code, SettingKeys.COUNTRY, country);
        }
    }

    static final List<Language> LANGUAGES = List.of(
        new Language("alb", "", "Shqip"),
        new Language("ara", "", "العربية"),
        new Language("bel", "", "Беларуская мова"),
        new Language("chn", "", "漢語"),
        new Language("deu", "DE", "Deutsch (Deutschland)"),
        new Language("deu", "AT", "Deutsch (Österreich)"),
        new Language("ell", "", "ελληνικά"),
        new Language("eng", "GB", "English (United Kingdom)"),
        new Language("eng", "US", "English (United States)"),
        new Language("spa", "", "Español"),
        new Language("fin", "", "Suomi"),
        new Language("fra", "FR", "Français (France)"),
        new Language("fra", "", "Français (Francophonie)"),
        new Language("hin", "", "हिन्दी"),
        new Language("hrv", "", "Hrvatski"),
        new Language("ind", "", "Bahasa Indonesia"),
        new Language("ita", "", "Italiano"),
        new Language("jpn", "", "日本語"),
        new Language("nld", "", "Nederlands"),
        new Language("pol", "", "Polszczyzna"),
        new Language("por", "PT", "Português (Portugal)"),
        new Language("por", "BR", "Português (Brasil)"),
        new Language("rus", "", "Русский язык"),
        new Language("vnm", "", "Tiếng Việt"),
        new Language("zsm", "", "Bahasa Melayu"));

    /** Gauge colours offered by v1 ({@code ProgressBarControl}). */
    static final List<String> GAUGE_COLOURS = List.of("RED", "ORANGE", "YELLOW", "LIMEGREEN", "CYAN", "DODGERBLUE",
        "VIOLET");

    /** Retentions offered ({@code STATS_RETENTION_DAYS}): forever, 30, 90 or 365 days. */
    static final List<Integer> RETENTIONS = List.of(0, 30, 90, 365);

    /**
     * A game of the home screen, as the list of games to show presents it.
     *
     * @param thumbnail its picture, or null
     */
    record GameChoice(String id, String name, Image thumbnail) {
    }

    /** Style class of a game of the list of games to show (a card with a check box, ticked when the game is shown). */
    static final String GAME_CHOICE_STYLE_CLASS = "settings-game";
    private static final double GAME_CHOICE_WIDTH = 200;
    private static final double GAME_PICTURE_WIDTH = GAME_CHOICE_WIDTH - 24;
    /** Pseudo-class of a game left out of the home screen. */
    private static final javafx.css.PseudoClass LEFT_OUT = javafx.css.PseudoClass.getPseudoClass("left-out");

    static final String MOUSE = "mouse_control";
    static final String TOBII = "tobii";

    private final BundleTranslations texts;
    private final SettingsService service;
    private final boolean macOs;
    private final List<GameChoice> games;
    private final SettingsForm form = new SettingsForm();
    private final GridPane grid = new GridPane();
    private int row;

    /** @param games the games of the home screen, in the order of the list of games to show */
    SettingsScreen(BundleTranslations texts, SettingsService service, boolean macOs, List<GameChoice> games) {
        this.texts = texts;
        this.service = service;
        this.macOs = macOs;
        this.games = List.copyOf(games);
    }

    static boolean isMacOs() {
        return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("mac");
    }

    /**
     * @param clickTile builds a click-only tile from a label and an action
     * @param onSave    receives the changed v1 keys (empty when nothing changed)
     * @param onCancel  leaves without changing anything
     * @param onCheckCalibration opens the calibration check over this screen (its changes are kept)
     * @param onOpenStudio opens BlooBloop Studio over this screen (its changes are kept)
     */
    Node view(BiFunction<String, Runnable, Node> clickTile, Consumer<Map<String, String>> onSave, Runnable onCancel,
              Runnable onCheckCalibration, Runnable onOpenStudio) {
        AppSettings current = service.settings();
        Settings game = current.game();
        grid.getStyleClass().add("settings-form");
        grid.setHgap(24);
        grid.setVgap(16);
        ColumnConstraints labels = new ColumnConstraints();
        labels.setHalignment(HPos.RIGHT);
        ColumnConstraints controls = new ColumnConstraints();
        controls.setHgrow(Priority.ALWAYS);
        grid.getColumnConstraints().addAll(labels, controls);

        section("settings.section.general");
        add("settings.language", language(game.locale()));
        section("settings.section.gaze");
        add("settings.eyeTracker", eyeTracker(current.eyeTracker()));
        add("settings.fixation", fixation(game.fixationLength().toMillis()));
        add("settings.gazeCursor", gazeCursor(current.gazeCursor()));
        add("settings.calibration", calibration(onCheckCalibration));
        add("settings.gaugeColour", gaugeColour(game.progressBarColor()));
        add("settings.gaugeSize", integer(SettingKeys.PROGRESS_BAR_SIZE, 15, 100, game.progressBarSize(), 5, "%"));
        section("settings.section.games");
        add("settings.speed", speed(game.animationSpeedRatio()));
        add("settings.effectsVolume", volume(SettingKeys.EFFECTS_VOLUME, game.effectsVolume()));
        add("settings.musicVolume", volume(SettingKeys.MUSIC_VOLUME, game.musicVolume()));
        add("settings.background", background(game.backgroundEnabled()));
        add("settings.backgroundStyle", backgroundStyle(game.backgroundStyle()));
        if (!games.isEmpty()) {
            section("settings.section.menu");
            addWide(shownGames(current.hiddenGames()));
        }
        section("settings.section.statistics");
        add("settings.statsRecording", statsRecording(current.statistics().recording()));
        add("settings.statsRetention", statsRetention(current.statistics().retentionDays()));
        section("settings.section.mascot");
        add("settings.section.mascot", mascotStudio(onOpenStudio));
        section("settings.section.sing");
        addWide(sing(current.sing(), current.gazeDrivenCursor()));
        form.snapshot();

        ScrollPane scroll = new ScrollPane(grid);
        scroll.setFitToWidth(true);
        scroll.getStyleClass().add("menu-scroll");
        VBox.setVgrow(scroll, Priority.ALWAYS);
        String profile = service.profile().profile().name();
        Label title = new Label(profile == null ? texts.text("settings.title")
            : texts.text("settings.titleProfile", profile));
        title.getStyleClass().add("screen-title");
        Label hint = new Label(texts.text("settings.hint"));
        hint.getStyleClass().add("hint");
        hint.setWrapText(true);
        FlowPane buttons = new FlowPane(16, 16,
            clickTile.apply(texts.text("settings.save"), () -> onSave.accept(form.changes())),
            clickTile.apply(texts.text("settings.cancel"), onCancel));
        buttons.setAlignment(Pos.CENTER);
        VBox screen = new VBox(16, title, hint, scroll, buttons);
        screen.setPadding(new Insets(24));
        screen.getStyleClass().add("settings-screen");
        return screen;
    }

    private void section(String key) {
        Label label = new Label(texts.text(key));
        label.getStyleClass().add("category-title");
        GridPane.setHalignment(label, HPos.LEFT);
        grid.add(label, 0, row++, 2, 1);
    }

    private void add(String key, Node control) {
        Label label = new Label(texts.text(key));
        label.setLabelFor(control);
        grid.add(label, 0, row);
        grid.add(control, 1, row++);
    }

    /** A control over both columns, under its section title. */
    private void addWide(Node control) {
        grid.add(control, 0, row++, 2, 1);
    }

    /** The games of the home screen, each ticked when shown, with its picture and name to recognise it. */
    private Node shownGames(HiddenGames hidden) {
        List<CheckBox> boxes = new ArrayList<>();
        FlowPane list = new FlowPane(12, 12);
        list.setId("settings-shown-games");
        // Wraps at the width of the form: the default wrap length makes the list far taller than its cards.
        list.prefWrapLengthProperty().bind(grid.widthProperty().subtract(8));
        for (GameChoice game : games) {
            CheckBox box = new CheckBox();
            box.setUserData(game.id());
            box.setSelected(!hidden.hides(game.id()));
            box.setAccessibleText(game.name());
            // The whole card toggles the box (below); the box itself still takes the keyboard (space).
            box.setMouseTransparent(true);
            boxes.add(box);
            list.getChildren().add(gameCard(game, box));
        }
        form.track(() -> Map.of(SettingKeys.HIDDEN_GAMES, hiddenValue(hidden, games.stream().map(GameChoice::id).toList(),
            boxes.stream().filter(box -> !box.isSelected()).map(box -> (String) box.getUserData()).toList())));
        Label count = new Label();
        Runnable updateCount = () -> count.setText(texts.text("settings.shownGames.count",
            boxes.stream().filter(CheckBox::isSelected).count(), boxes.size()));
        boxes.forEach(box -> box.selectedProperty().addListener((observable, before, now) -> updateCount.run()));
        updateCount.run();
        javafx.scene.control.Button all = new javafx.scene.control.Button(texts.text("settings.shownGames.all"));
        all.setId("settings-shown-games-all");
        all.setOnAction(event -> boxes.forEach(box -> box.setSelected(true)));
        javafx.scene.control.Button none = new javafx.scene.control.Button(texts.text("settings.shownGames.none"));
        none.setId("settings-shown-games-none");
        none.setOnAction(event -> boxes.forEach(box -> box.setSelected(false)));
        FlowPane actions = new FlowPane(12, 12, all, none, count);
        actions.setAlignment(Pos.CENTER_LEFT);
        Label hint = new Label(texts.text("settings.shownGames.hint"));
        hint.getStyleClass().add("hint");
        hint.setWrapText(true);
        return new VBox(12, hint, actions, list);
    }

    /**
     * A game of the list: its picture with the box over its corner and its whole name; clicking anywhere on it
     * toggles the box, and a game left out is dimmed.
     */
    private static Node gameCard(GameChoice game, CheckBox box) {
        StackPane picture = new StackPane();
        picture.setMinSize(GAME_PICTURE_WIDTH, GAME_PICTURE_WIDTH / 2);
        picture.setPrefSize(GAME_PICTURE_WIDTH, GAME_PICTURE_WIDTH / 2);
        if (game.thumbnail() != null) {
            ImageView view = new ImageView(game.thumbnail());
            view.setFitWidth(GAME_PICTURE_WIDTH);
            view.setFitHeight(GAME_PICTURE_WIDTH / 2);
            view.setPreserveRatio(true);
            picture.getChildren().add(view);
        }
        StackPane.setAlignment(box, Pos.TOP_LEFT);
        picture.getChildren().add(box);
        // A Text wrapped at a fixed width: its height counts every line, so the card shows the whole name.
        javafx.scene.text.Text name = new javafx.scene.text.Text(game.name());
        name.getStyleClass().add("settings-game-name");
        name.setWrappingWidth(GAME_PICTURE_WIDTH);
        name.setTextAlignment(javafx.scene.text.TextAlignment.CENTER);
        VBox card = new VBox(8, picture, name);
        card.setAlignment(Pos.TOP_CENTER);
        card.setPrefWidth(GAME_CHOICE_WIDTH);
        card.getStyleClass().addAll("tile", GAME_CHOICE_STYLE_CLASS);
        card.setId("settings-game-" + game.id());
        card.setOnMouseClicked(event -> box.setSelected(!box.isSelected()));
        Runnable dim = () -> card.pseudoClassStateChanged(LEFT_OUT, !box.isSelected());
        box.selectedProperty().addListener((observable, before, now) -> dim.run());
        dim.run();
        return card;
    }

    /**
     * {@code HIDDEN_GAMES} after the choice: the unticked games of the list, after the hidden ids of games not in
     * the list (a game missing from this installation), which are kept.
     */
    static String hiddenValue(HiddenGames before, List<String> listed, List<String> unticked) {
        List<String> ids = new ArrayList<>(before.ids().stream().filter(id -> !listed.contains(id)).toList());
        ids.addAll(unticked);
        return HiddenGames.of(ids).value();
    }

    private Node language(Locale locale) {
        ChoiceBox<Language> box = new ChoiceBox<>();
        box.getItems().addAll(LANGUAGES);
        box.setConverter(converter(Language::name));
        box.setValue(languageOf(locale));
        form.track(() -> box.getValue() == null ? Map.of() : box.getValue().keys());
        return box;
    }

    /** The v1 language of {@code locale}: same language and country, else same language. */
    static Language languageOf(Locale locale) {
        String code = LegacySettingsReader.legacyLanguage(locale);
        return LANGUAGES.stream().filter(l -> l.code().equals(code) && l.country().equals(locale.getCountry()))
            .findFirst()
            .orElseGet(() -> LANGUAGES.stream().filter(l -> l.code().equals(code)).findFirst().orElse(null));
    }

    private Node eyeTracker(String configured) {
        ChoiceBox<String> box = new ChoiceBox<>();
        box.getItems().addAll(trackerChoices(configured, macOs));
        box.setConverter(converter(this::trackerName));
        String value = configured.trim().toLowerCase(Locale.ROOT);
        // No Tobii support on macOS: the (default) tobii value works as the mouse there.
        box.setValue(box.getItems().contains(value) ? value : MOUSE);
        form.track(() -> Map.of(SettingKeys.EYE_TRACKER, box.getValue()));
        Label restart = new Label(texts.text("settings.restartTracker"));
        restart.getStyleClass().add("settings-warning");
        restart.setWrapText(true);
        String running = service.runningTracker().trim().toLowerCase(Locale.ROOT);
        if (!box.getItems().contains(running)) {
            running = MOUSE;
        }
        restart.visibleProperty().bind(box.valueProperty().isNotEqualTo(running));
        restart.managedProperty().bind(restart.visibleProperty());
        return new VBox(8, box, restart);
    }

    /**
     * Trackers offered: the mouse (also a pointer driven by another program), Tobii except on macOS, and the
     * configured value if it is another one (EyeTribe, still used with GazePlay 1.x), so that it is never
     * changed without the user choosing to.
     */
    static List<String> trackerChoices(String configured, boolean macOs) {
        List<String> choices = new ArrayList<>(List.of(MOUSE));
        if (!macOs) {
            choices.add(TOBII);
        }
        String value = configured.trim().toLowerCase(Locale.ROOT);
        if (!value.isEmpty() && !value.equals(MOUSE) && !value.equals(TOBII)) {
            choices.add(value);
        }
        return choices;
    }

    private String trackerName(String value) {
        String key = "settings.tracker." + value;
        return texts.has(key) ? texts.text(key) : value;
    }

    /** Opens the calibration check: a caregiver control, by click (or keyboard), never by gaze. */
    private Node calibration(Runnable onCheck) {
        javafx.scene.control.Button open = new javafx.scene.control.Button(texts.text("settings.calibration.check"));
        open.setId("settings-calibration-check");
        open.setOnAction(event -> onCheck.run());
        return open;
    }

    /**
     * Opens BlooBloop Studio (ADR-0016), where the mascot preferences of the profile are chosen: a caregiver control,
     * by click (or keyboard), like the calibration check.
     */
    private Node mascotStudio(Runnable onOpen) {
        javafx.scene.control.Button open = new javafx.scene.control.Button(texts.text("settings.mascot.studio"));
        open.setId("settings-mascot-studio");
        open.setOnAction(event -> onOpen.run());
        Label hint = new Label(texts.text("settings.mascot.hint"));
        hint.getStyleClass().add("hint");
        hint.setWrapText(true);
        return new VBox(8, open, hint);
    }

    /**
     * "Let's sing" (ADR-0017): the switch, with what it does on the Internet, and the list of videos (title and
     * short link), which the caregiver adds by link, renames, removes and orders. A link is checked when added,
     * with a clear message when it is not a YouTube link. With a gaze-driven pointer, whose program clicks where the
     * user looks, the section is shown but cannot be changed: turning it on means going to the Internet.
     */
    private Node sing(net.gazeplay.core.sing.SingSettings current, boolean locked) {
        CheckBox enabled = new CheckBox(texts.text("settings.sing.enabled"));
        enabled.setId("settings-sing-enabled");
        enabled.setSelected(current.enabled());
        form.track(() -> Map.of(SettingKeys.SING_ENABLED, Boolean.toString(enabled.isSelected())));
        Label consent = new Label(texts.text("settings.sing.consent"));
        consent.setId("settings-sing-consent");
        consent.getStyleClass().add("settings-warning");
        consent.setWrapText(true);
        Label hint = new Label(texts.text("settings.sing.hint"));
        hint.getStyleClass().add("hint");
        hint.setWrapText(true);

        javafx.scene.control.ListView<net.gazeplay.core.sing.SingVideo> list = new javafx.scene.control.ListView<>();
        list.setId("settings-sing-list");
        list.getItems().setAll(current.videos());
        list.setPrefHeight(200);
        list.setCellFactory(view -> new ListCell<>() {
            @Override
            protected void updateItem(net.gazeplay.core.sing.SingVideo item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null
                    : item.title() + "  —  " + net.gazeplay.core.sing.YouTubeLinks.shortLink(item.id()));
            }
        });
        form.track(() -> Map.of(SettingKeys.SING_VIDEOS, net.gazeplay.core.sing.SingVideos.format(list.getItems())));
        Label videosLabel = new Label(texts.text("settings.sing.videos"));
        videosLabel.setLabelFor(list);

        javafx.scene.control.TextField link = new javafx.scene.control.TextField();
        link.setId("settings-sing-link");
        link.setPromptText(texts.text("settings.sing.link"));
        link.setPrefColumnCount(32);
        javafx.scene.control.TextField title = new javafx.scene.control.TextField();
        title.setId("settings-sing-title");
        title.setPromptText(texts.text("settings.sing.titleField"));
        title.setPrefColumnCount(20);
        Label error = new Label();
        error.setId("settings-sing-error");
        error.getStyleClass().add("settings-warning");
        error.setWrapText(true);
        error.managedProperty().bind(error.visibleProperty());
        error.setVisible(false);
        Consumer<String> showError = message -> {
            error.setText(message == null ? "" : message);
            error.setVisible(message != null);
        };

        javafx.scene.control.Button add = button("settings-sing-add", "settings.sing.add", () -> {
            net.gazeplay.core.sing.SingVideos.Addition addition = net.gazeplay.core.sing.SingVideos.add(
                List.copyOf(list.getItems()), link.getText(), title.getText(),
                texts.text("settings.sing.defaultTitle", list.getItems().size() + 1));
            if (!addition.added()) {
                String key = "settings.sing.error." + addition.refusal().name();
                // Only the full list says a number: the other texts are not formatted (their quotes stay as written).
                showError.accept(addition.refusal() == net.gazeplay.core.sing.SingVideos.Refusal.FULL
                    ? texts.text(key, net.gazeplay.core.sing.SingVideos.MAX_VIDEOS) : texts.text(key));
                return;
            }
            list.getItems().setAll(addition.videos());
            list.getSelectionModel().selectLast();
            link.clear();
            title.clear();
            showError.accept(null);
        });
        link.setOnAction(event -> add.fire());
        javafx.scene.control.Button rename = button("settings-sing-rename", "settings.sing.rename", () -> {
            int index = list.getSelectionModel().getSelectedIndex();
            String text = net.gazeplay.core.sing.SingVideo.cleanTitle(title.getText());
            if (index >= 0 && !text.isEmpty()) {
                list.getItems().set(index, list.getItems().get(index).withTitle(text));
                list.getSelectionModel().select(index);
                title.clear();
            }
        });
        javafx.scene.control.Button remove = button("settings-sing-remove", "settings.sing.remove", () -> {
            int index = list.getSelectionModel().getSelectedIndex();
            if (index >= 0) {
                list.getItems().remove(index);
            }
        });
        javafx.scene.control.Button up = button("settings-sing-up", "settings.sing.up", () -> moveVideo(list, -1));
        javafx.scene.control.Button down = button("settings-sing-down", "settings.sing.down", () -> moveVideo(list, 1));
        javafx.beans.binding.BooleanBinding none = list.getSelectionModel().selectedIndexProperty().lessThan(0);
        for (javafx.scene.control.Button selectionButton : List.of(rename, remove, up, down)) {
            selectionButton.disableProperty().bind(none);
        }

        FlowPane listActions = new FlowPane(12, 12, up, down, remove, rename);
        FlowPane addRow = new FlowPane(12, 12, link, title, add);
        addRow.setAlignment(Pos.CENTER_LEFT);
        VBox editor = new VBox(12, enabled, consent, hint, videosLabel, list, listActions, addRow, error);
        editor.setId("settings-sing");
        if (!locked) {
            return editor;
        }
        editor.setDisable(true);
        Label lockedHint = new Label(texts.text("settings.sing.locked"));
        lockedHint.setId("settings-sing-locked");
        lockedHint.getStyleClass().add("settings-warning");
        lockedHint.setWrapText(true);
        return new VBox(12, lockedHint, editor);
    }

    private javafx.scene.control.Button button(String id, String key, Runnable action) {
        javafx.scene.control.Button button = new javafx.scene.control.Button(texts.text(key));
        button.setId(id);
        button.setOnAction(event -> action.run());
        return button;
    }

    /** Moves the selected video of {@code list} by {@code delta} places, keeping it selected. */
    private static void moveVideo(javafx.scene.control.ListView<net.gazeplay.core.sing.SingVideo> list, int delta) {
        int index = list.getSelectionModel().getSelectedIndex();
        List<net.gazeplay.core.sing.SingVideo> moved = net.gazeplay.core.sing.SingVideos.move(
            List.copyOf(list.getItems()), index, delta);
        if (moved.equals(list.getItems())) {
            return;
        }
        list.getItems().setAll(moved);
        list.getSelectionModel().select(index + delta);
    }

    private Node fixation(long millis) {
        Spinner<Double> spinner = new Spinner<>(0.1, 10, millis / 1000.0, 0.1);
        spinner.getValueFactory().setConverter(converter(value -> String.format(Locale.ROOT, "%.1f s", value)));
        form.track(() -> Map.of(SettingKeys.FIXATION_LENGTH, fixationMillis(spinner.getValue())));
        return spinner;
    }

    /** {@code FIXATION_LENGTH}: whole milliseconds, as v1. */
    static String fixationMillis(double seconds) {
        return Long.toString(Math.round(seconds * 1000));
    }

    private Node speed(double ratio) {
        Spinner<Double> spinner = new Spinner<>(0.1, 10, ratio, 0.1);
        spinner.getValueFactory().setConverter(converter(value -> String.format(Locale.ROOT, "x%.2f", value)));
        form.track(() -> Map.of(SettingKeys.ANIMATION_SPEED_RATIO, decimal(spinner.getValue())));
        return spinner;
    }

    /** A ratio as v1 writes a double, rounded to 2 decimals ({@code 1.5}, {@code 0.25}). */
    static String decimal(double value) {
        return Double.toString(Math.round(value * 100) / 100.0);
    }

    private Node volume(String key, double ratio) {
        Spinner<Integer> spinner = new Spinner<>(0, 100, (int) Math.round(ratio * 100), 5);
        spinner.getValueFactory().setConverter(converter(value -> value + " %"));
        form.track(() -> Map.of(key, decimal(spinner.getValue() / 100.0)));
        return spinner;
    }

    private Node integer(String key, int min, int max, int value, int step, String unit) {
        Spinner<Integer> spinner = new Spinner<>(min, max, value, step);
        spinner.getValueFactory().setConverter(converter(v -> v + " " + unit));
        form.track(() -> Map.of(key, Integer.toString(spinner.getValue())));
        return spinner;
    }

    private Node gazeCursor(AppSettings.GazeCursor value) {
        ChoiceBox<AppSettings.GazeCursor> box = new ChoiceBox<>();
        box.getItems().addAll(AppSettings.GazeCursor.values());
        box.setConverter(converter(v -> texts.text("settings.gazeCursor." + v.name())));
        box.setValue(value);
        form.track(() -> Map.of(SettingKeys.GAZE_DRIVEN_CURSOR, gazeCursorValue(box.getValue())));
        return box;
    }

    /** {@code GAZE_DRIVEN_CURSOR}: {@code false}, {@code true} or {@code keyboard}. */
    static String gazeCursorValue(AppSettings.GazeCursor value) {
        return switch (value) {
            case OFF -> "false";
            case CONFIRM -> "true";
            case KEYBOARD -> "keyboard";
        };
    }

    private Node gaugeColour(String configured) {
        ComboBox<String> box = new ComboBox<>();
        box.getItems().addAll(GAUGE_COLOURS);
        String current = GAUGE_COLOURS.stream().filter(c -> c.equalsIgnoreCase(configured)).findFirst()
            .orElse(configured);
        if (!box.getItems().contains(current)) {
            box.getItems().add(current);
        }
        box.setCellFactory(list -> new ColourCell());
        box.setButtonCell(new ColourCell());
        box.setValue(current);
        form.track(() -> Map.of(SettingKeys.PROGRESS_BAR_COLOR, box.getValue()));
        return box;
    }

    /** A gauge colour: a disc of that colour and its name. */
    private final class ColourCell extends ListCell<String> {
        @Override
        protected void updateItem(String item, boolean empty) {
            super.updateItem(item, empty);
            if (empty || item == null) {
                setText(null);
                setGraphic(null);
                return;
            }
            String key = "settings.colour." + item;
            setText(texts.has(key) ? texts.text(key) : item);
            Color colour;
            try {
                colour = Color.web(item);
            } catch (IllegalArgumentException e) {
                colour = Color.YELLOW;
            }
            setGraphic(new Circle(9, colour));
        }
    }

    private Node background(boolean enabled) {
        CheckBox box = new CheckBox();
        box.setSelected(enabled);
        form.track(() -> Map.of(SettingKeys.BACKGROUND_ENABLED, Boolean.toString(box.isSelected())));
        return box;
    }

    private Node statsRecording(StatsPolicy.Recording value) {
        ChoiceBox<StatsPolicy.Recording> box = new ChoiceBox<>();
        box.setId("settings-stats-recording");
        box.getItems().addAll(StatsPolicy.Recording.values());
        box.setConverter(converter(v -> texts.text("settings.statsRecording." + v.name())));
        box.setValue(value);
        form.track(() -> Map.of(SettingKeys.STATS_RECORDING, box.getValue().value()));
        Label hint = new Label(texts.text("settings.statsRecording.hint"));
        hint.getStyleClass().add("hint");
        hint.setWrapText(true);
        return new VBox(8, box, hint);
    }

    private Node statsRetention(int days) {
        ChoiceBox<Integer> box = new ChoiceBox<>();
        box.setId("settings-stats-retention");
        box.getItems().addAll(retentionChoices(days));
        box.setConverter(converter(v -> retentionText(texts, v)));
        box.setValue(days);
        form.track(() -> Map.of(SettingKeys.STATS_RETENTION_DAYS, Integer.toString(box.getValue())));
        Label hint = new Label(texts.text("settings.statsRetention.hint"));
        hint.getStyleClass().add("hint");
        hint.setWrapText(true);
        return new VBox(8, box, hint);
    }

    /** {@link #RETENTIONS}, and the configured value if it is another one (written by hand), never changed silently. */
    static List<Integer> retentionChoices(int configured) {
        List<Integer> choices = new ArrayList<>(RETENTIONS);
        if (!choices.contains(configured)) {
            choices.add(configured);
        }
        return choices;
    }

    /** A retention as shown: "Unlimited", or a number of days. */
    static String retentionText(BundleTranslations texts, int days) {
        return days == 0 ? texts.text("settings.statsRetention.forever") : texts.text("settings.statsRetention.days", days);
    }

    private Node backgroundStyle(BackgroundStyle style) {
        ChoiceBox<BackgroundStyle> box = new ChoiceBox<>();
        box.getItems().addAll(BackgroundStyle.values());
        box.setConverter(converter(v -> texts.text("settings.backgroundStyle." + v.name())));
        box.setValue(style);
        form.track(() -> Map.of(SettingKeys.BACKGROUND_STYLE, box.getValue().name()));
        return box;
    }

    /** Display only: the controls are never editable as text. */
    private static <T> StringConverter<T> converter(java.util.function.Function<T, String> toText) {
        return new StringConverter<>() {
            @Override
            public String toString(T value) {
                return value == null ? "" : toText.apply(value);
            }

            @Override
            public T fromString(String text) {
                throw new UnsupportedOperationException("not editable");
            }
        };
    }
}
