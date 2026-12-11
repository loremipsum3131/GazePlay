package net.gazeplay.app;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.image.Image;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import net.gazeplay.core.gaze.FxGazeService;
import net.gazeplay.core.i18n.BundleTranslations;
import net.gazeplay.core.session.DefaultGameScope;
import net.gazeplay.core.settings.AppSettings;
import net.gazeplay.core.settings.ProfileSettings;

import java.net.URL;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Start-up choice of the player (v1 {@code UserProfileContext}), shown only when there are named profiles and
 * no {@code --user} / {@code --default-user}: one tile per profile, with its picture and name, selectable by
 * gaze or click with the rules of the menu tiles. Profiles are created and edited with GazePlay 1.x for now.
 * <p>
 * Uses the settings of the default profile (fixation, gaze-driven cursor), as the v1 screen did.
 */
final class ProfileScreen implements AutoCloseable {

    /** A profile offered, with its picture file (already checked by {@code Profiles.picture}). */
    record Choice(ProfileSettings settings, Optional<Path> picture) {
    }

    private final FxGazeService gaze;
    private final AppSettings settings;
    private final BundleTranslations texts;
    private final DefaultGameScope scope = new DefaultGameScope();
    private final long shownAt = System.nanoTime();
    private boolean chosen;

    ProfileScreen(FxGazeService gaze, AppSettings settings, BundleTranslations texts) {
        this.gaze = gaze;
        this.settings = settings;
        this.texts = texts;
    }

    /**
     * @param defaultProfile the default profile, offered first as in v1
     * @param onChosen       called once, with the chosen profile
     */
    Node view(Choice defaultProfile, List<Choice> profiles, Consumer<ProfileSettings> onChosen) {
        FlowPane tiles = new FlowPane(24, 24);
        tiles.setAlignment(Pos.CENTER);
        tiles.setPadding(new Insets(24));
        tiles.getChildren().add(tile(texts.text("profiles.default"), picture(defaultProfile, "default-profile.png"),
            defaultProfile.settings(), onChosen));
        for (Choice profile : profiles) {
            tiles.getChildren().add(tile(Objects.requireNonNullElse(profile.settings().profile().name(), ""),
                picture(profile, "profile.png"), profile.settings(), onChosen));
        }
        ScrollPane scroll = new ScrollPane(tiles);
        scroll.setFitToWidth(true);
        scroll.getStyleClass().add("menu-scroll");
        Label title = new Label(texts.text("profiles.title"));
        title.getStyleClass().add("screen-title");
        BorderPane screen = new BorderPane(scroll, title, null, null, null);
        BorderPane.setMargin(title, new Insets(24));
        return screen;
    }

    private Node tile(String name, Image picture, ProfileSettings profile, Consumer<ProfileSettings> onChosen) {
        return SelectionTile.create(gaze, scope, name, picture, () -> {
            if (!chosen) {
                chosen = true;
                onChosen.accept(profile);
            }
        }, true, settings.game().fixationLength(), settings.gazeDrivenCursor(), () -> shownAt);
    }

    /** The profile's picture, else the v1 picture of a profile without one; decoded in the background. */
    private static Image picture(Choice choice, String fallback) {
        String url = choice.picture().map(path -> path.toUri().toString()).orElseGet(() -> {
            URL resource = ProfileScreen.class.getResource("profiles/" + fallback);
            return resource == null ? null : resource.toExternalForm();
        });
        return url == null ? null
            : new Image(url, SelectionTile.PICTURE_WIDTH, SelectionTile.PICTURE_HEIGHT, true, true, true);
    }

    /** Releases the gaze registrations of the screen. */
    @Override
    public void close() {
        scope.close();
    }
}
