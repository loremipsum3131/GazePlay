package net.gazeplay.core.session;

import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.ParallelTransition;
import javafx.animation.PauseTransition;
import javafx.animation.RotateTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.SequentialTransition;
import javafx.animation.TranslateTransition;
import javafx.scene.image.Image;
import javafx.scene.layout.Pane;
import javafx.scene.media.AudioClip;
import javafx.scene.paint.Color;
import javafx.scene.paint.ImagePattern;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;
import net.gazeplay.sdk.GameScope;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.SplittableRandom;

/**
 * The v1 win transition ({@code Bravo.playWinTransition} with {@code setConfettiOnStart}), same timings: 100
 * confetti falling for 1.5 to 6.5 s; after 500 ms the picture, a third of the height, fades in (917 ms) while
 * it zooms to 95 % of the height and back three times (1833 ms each); then 1 s before {@code then}.
 */
final class Celebration {

    static final URL PICTURE = Objects.requireNonNull(Celebration.class.getResource("/net/gazeplay/core/celebration/bravo.gif"));
    static final URL APPLAUSE = Objects.requireNonNull(Celebration.class.getResource("/net/gazeplay/core/celebration/applause.mp3"));
    private static final Logger log = LoggerFactory.getLogger(Celebration.class);
    private static final double SOUND_MS = 6000;
    private static final double START_DELAY_MS = 500;
    private static final int ZOOM_CYCLES = 3;
    private static final double ZOOM_MS = (SOUND_MS - START_DELAY_MS) / ZOOM_CYCLES;
    private static final double INITIAL_HEIGHT_RATIO = 1d / 3d;
    private static final double FINAL_HEIGHT_RATIO = 0.95d;
    private static final double NEXT_ROUND_DELAY_MS = 1000;
    private static final int CONFETTI = 100;

    private final Pane root;
    private final GameScope scope;
    private final double effectsVolume;
    private final boolean sound;
    /** Separate from the game's random: confetti must not change the game's replayable sequence. */
    private final SplittableRandom confettiRandom = new SplittableRandom();
    // Registered once in the scope and reused: a game celebrates every round.
    private final PauseTransition wait = new PauseTransition();
    private final ParallelTransition confettiFall = new ParallelTransition();
    private final SequentialTransition full = new SequentialTransition();
    private final List<javafx.scene.Node> added = new ArrayList<>();
    private boolean playing;
    private Image bravoImage;

    Celebration(Pane root, GameScope scope, double effectsVolume, boolean sound) {
        this.root = root;
        this.scope = scope;
        this.effectsVolume = effectsVolume;
        this.sound = sound;
        scope.animate(wait);
        scope.animate(confettiFall);
        scope.animate(full);
        confettiFall.setOnFinished(event -> confettiFall.getChildren().clear());
    }

    void play(java.time.Duration delay, Runnable then) {
        if (playing) {
            return; // v1: a second call while the picture is shown is ignored
        }
        playing = true;
        wait.setDuration(Duration.millis((double) Math.max(0, delay.toMillis())));
        wait.setOnFinished(event -> start(then));
        wait.playFromStart();
    }

    private void start(Runnable then) {
        double width = root.getWidth();
        double height = root.getHeight();
        confetti(width, height);
        if (bravoImage == null) {
            bravoImage = new Image(PICTURE.toExternalForm()); // small (87 kB), decoded once per game
        }
        Image image = bravoImage;
        double initialHeight = height * INITIAL_HEIGHT_RATIO;
        double initialWidth = initialHeight * image.getWidth() / image.getHeight();
        Rectangle picture = new Rectangle((width - initialWidth) / 2, (height - initialHeight) / 2, initialWidth,
            initialHeight);
        picture.setFill(new ImagePattern(image));
        picture.setOpacity(0);
        picture.setMouseTransparent(true);
        root.getChildren().add(picture);
        added.add(picture);

        FadeTransition fadeIn = new FadeTransition(Duration.millis(ZOOM_MS / 2), picture);
        fadeIn.setFromValue(0);
        fadeIn.setToValue(1);
        ScaleTransition zoom = new ScaleTransition(Duration.millis(ZOOM_MS), picture);
        zoom.setInterpolator(Interpolator.LINEAR);
        double by = (1 / INITIAL_HEIGHT_RATIO) / (1 / FINAL_HEIGHT_RATIO) - 1;
        zoom.setByX(by);
        zoom.setByY(by);
        zoom.setCycleCount(ZOOM_CYCLES);
        zoom.setAutoReverse(true);
        full.getChildren().setAll(
            new PauseTransition(Duration.millis(START_DELAY_MS)),
            new ParallelTransition(fadeIn, zoom),
            new PauseTransition(Duration.millis(NEXT_ROUND_DELAY_MS)));
        full.setOnFinished(event -> {
            confettiFall.stop();
            confettiFall.getChildren().clear();
            root.getChildren().removeAll(added);
            added.clear();
            playing = false;
            then.run();
        });
        full.playFromStart();
        if (sound && effectsVolume > 0) {
            try {
                applause().play(effectsVolume);
            } catch (RuntimeException e) {
                log.warn("Cannot play the applause", e);
            }
        }
    }

    private AudioClip applauseClip;

    private AudioClip applause() {
        if (applauseClip == null) {
            applauseClip = new AudioClip(APPLAUSE.toExternalForm());
            AudioClip clip = applauseClip;
            scope.onClose(clip::stop);
        }
        return applauseClip;
    }

    private void confetti(double width, double height) {
        for (int i = 0; i <= CONFETTI; i++) {
            Rectangle piece = new Rectangle(-100, -100, height / 30, height / 15);
            piece.setFill(Color.color(confettiRandom.nextDouble(), confettiRandom.nextDouble(),
                confettiRandom.nextDouble()));
            piece.setMouseTransparent(true);
            root.getChildren().add(piece);
            added.add(piece);
            Duration duration = Duration.millis(1500 + confettiRandom.nextDouble() * 5000);
            TranslateTransition fall = new TranslateTransition(duration, piece);
            fall.setInterpolator(Interpolator.LINEAR);
            fall.setFromX(confettiRandom.nextDouble() * 1.1 * width);
            fall.setFromY(0);
            fall.setToY(height);
            RotateTransition spin = new RotateTransition(duration, piece);
            spin.setInterpolator(Interpolator.LINEAR);
            spin.setByAngle(-360 + confettiRandom.nextDouble() * 2 * 720);
            FadeTransition fade = new FadeTransition(duration, piece);
            fade.setInterpolator(Interpolator.LINEAR);
            fade.setFromValue(0);
            fade.setToValue(0.8);
            ParallelTransition all = new ParallelTransition(fall, spin, fade);
            all.setOnFinished(event -> root.getChildren().remove(piece));
            confettiFall.getChildren().add(all);
        }
        confettiFall.playFromStart();
    }
}
