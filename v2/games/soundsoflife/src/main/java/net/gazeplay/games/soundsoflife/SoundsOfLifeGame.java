package net.gazeplay.games.soundsoflife;

import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.scene.Group;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.image.ImageView;
import javafx.util.Duration;
import net.gazeplay.games.soundsoflife.logic.Scenes;
import net.gazeplay.gaze.GazeEventType;
import net.gazeplay.sdk.DwellRegistration;
import net.gazeplay.sdk.DwellSpec;
import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;

import java.util.List;

/**
 * Sounds of life (v1 {@code soundsoflife.SoundsOfLife} and {@code SoundMakingEntity}): a scene of animals or objects;
 * looking at one makes it wiggle and play its next sound. Gameplay identical to v1.
 */
@GazePlayGame(id = "soundsoflife", legacyName = "SoundsOfLife",
    category = GameCategory.SELECTION, variants = SoundsOfLifeVariant.class)
public final class SoundsOfLifeGame implements Game<SoundsOfLifeVariant> {

    static final String ELEMENT_STYLE = "soundsoflife-element";
    static final String GAUGE_STYLE = "soundsoflife-gauge";

    @Override
    public void start(GameContext context, SoundsOfLifeVariant variant) {
        Scenes.Scene scene = variant.scene();
        String folder = scene.folder() + "/";
        double width = context.widthProperty().get();
        double height = context.heightProperty().get();
        // v1: everything is scaled so that the background fits the screen.
        double scale = Math.min(width / scene.backgroundWidth(), height / scene.backgroundHeight());
        double offsetX = 0;
        double offsetY = 0;
        if (context.settings().backgroundEnabled()) {
            ImageView background = new ImageView(context.assets().image(folder + "background.jpg"));
            background.setFitWidth(scene.backgroundWidth() * scale);
            background.setFitHeight(scene.backgroundHeight() * scale);
            // v1: the elements are placed from the background's corner, (0, 0) when there is no background.
            offsetX = (width - background.getFitWidth()) / 2;
            offsetY = (height - background.getFitHeight()) / 2;
            background.setX(offsetX);
            background.setY(offsetY);
            context.root().getChildren().add(background);
        }
        int index = 0;
        for (Scenes.Element element : scene.elements()) {
            context.root().getChildren().add(createElement(context, folder, element, scale, offsetX, offsetY, index));
            index++;
        }
    }

    private static Group createElement(GameContext context, String folder, Scenes.Element element, double scale,
                                       double offsetX, double offsetY, int index) {
        ImageView picture = new ImageView(context.assets().image(folder + element.image()));
        picture.setFitWidth(element.width() * scale * element.scale());
        picture.setFitHeight(element.height() * scale * element.scale());
        double x = element.x() * scale + offsetX;
        double y = element.y() * scale + offsetY;
        picture.setX(x - picture.getFitWidth() / 2);
        picture.setY(y - picture.getFitHeight() / 2);

        ProgressIndicator gauge = new ProgressIndicator(0);
        double size = Math.min(picture.getFitWidth(), picture.getFitHeight()) / 2;
        gauge.setPrefSize(size, size);
        gauge.setLayoutX(x - size / 2);
        gauge.setLayoutY(y - size / 2);
        gauge.setOpacity(0);
        gauge.setStyle(context.settings().progressBarStyle());
        gauge.getStyleClass().add(GAUGE_STYLE);

        Group node = new Group(picture, gauge);
        node.getStyleClass().add(ELEMENT_STYLE);
        node.setId(ELEMENT_STYLE + "-" + index);

        // v1: the element wiggles for 3 s when it plays a sound.
        Timeline wiggle = context.scope().animate(new Timeline(
            new KeyFrame(Duration.seconds(0.5), new KeyValue(picture.rotateProperty(), 10)),
            new KeyFrame(Duration.seconds(1), new KeyValue(picture.rotateProperty(), -10)),
            new KeyFrame(Duration.seconds(1.5), new KeyValue(picture.rotateProperty(), 10)),
            new KeyFrame(Duration.seconds(2), new KeyValue(picture.rotateProperty(), -10)),
            new KeyFrame(Duration.seconds(2.5), new KeyValue(picture.rotateProperty(), 10)),
            new KeyFrame(Duration.seconds(3), new KeyValue(picture.rotateProperty(), 0))));

        List<String> sounds = element.sounds();
        // v1: the sounds are played in turn, from a random one.
        int[] next = {context.random().nextInt(sounds.size())};

        // v1: a Timeline of FIXATION_LENGTH started at each entry (no start delay); the gauge shows meanwhile.
        DwellRegistration dwell = context.gaze().onDwell(node, DwellSpec.of(context.settings().fixationLength()), () -> {
            gauge.setOpacity(0);
            wiggle.playFromStart();
            context.audio().play(folder + sounds.get(next[0]));
            next[0] = (next[0] + 1) % sounds.size();
            context.stats().goalReached();
        });
        gauge.progressProperty().bind(dwell.progressProperty());
        context.gaze().onGaze(node, (type, localX, localY) -> {
            if (type == GazeEventType.ENTERED) {
                gauge.setOpacity(1);
            } else if (type == GazeEventType.EXITED) {
                gauge.setOpacity(0);
            }
        });
        return node;
    }
}
