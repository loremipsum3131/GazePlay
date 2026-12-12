package net.gazeplay.games.soundsoflife;

import net.gazeplay.games.soundsoflife.logic.Scenes;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ScenesTest {

    @Test
    void everyPictureAndSoundOfTheScenesIsShipped() {
        for (SoundsOfLifeVariant variant : SoundsOfLifeVariant.values()) {
            Scenes.Scene scene = variant.scene();
            String folder = "/games/soundsoflife/" + scene.folder() + "/";
            assertThat(getClass().getResource(folder + "background.jpg")).isNotNull();
            assertThat(scene.elements()).isNotEmpty();
            for (Scenes.Element element : scene.elements()) {
                assertThat(getClass().getResource(folder + element.image())).as(element.image()).isNotNull();
                assertThat(element.sounds()).isNotEmpty();
                for (String sound : element.sounds()) {
                    assertThat(getClass().getResource(folder + sound)).as(sound).isNotNull();
                }
                assertThat(element.x()).isBetween(0.0, scene.backgroundWidth());
                assertThat(element.y()).isBetween(0.0, scene.backgroundHeight());
            }
        }
    }

    @Test
    void theV1FarmIsKept() {
        Scenes.Scene farm = Scenes.of(Scenes.Name.FARM);
        assertThat(farm.backgroundWidth()).isEqualTo(6300);
        Scenes.Element horse = farm.elements().getFirst();
        assertThat(horse.image()).isEqualTo("horse.png");
        assertThat(horse.scale()).isEqualTo(4.4);
        assertThat(horse.sounds()).containsExactly("horse.mp3", "horse2.mp3");
    }
}
