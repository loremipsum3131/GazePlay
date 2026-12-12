package net.gazeplay.games.labyrinth;

import net.gazeplay.games.labyrinth.logic.Layout.ArrowPlacement;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

class LabyrinthVariantTest {

    @Test
    void v1TabsAndControls() {
        assertThat(Arrays.stream(LabyrinthVariant.values()).filter(v -> v.group().equals("MOUSE")))
            .hasSize(8).noneMatch(LabyrinthVariant::otherCharacter);
        assertThat(Arrays.stream(LabyrinthVariant.values()).filter(v -> v.group().equals("OTHER")))
            .hasSize(8).allMatch(LabyrinthVariant::otherCharacter);
        // v1: animated when the label starts with "Anime", that is the names containing "ANLOOK" or "ANSELECT".
        for (LabyrinthVariant variant : LabyrinthVariant.values()) {
            assertThat(variant.animated()).as(variant.name())
                .isEqualTo(variant.name().contains("ANLOOK") || variant.name().contains("ANSELECT"));
            assertThat(variant.usesArrows()).as(variant.name()).isEqualTo(!variant.name().contains("SELECT"));
            if (variant.usesArrows()) {
                ArrowPlacement expected = variant.name().endsWith("DESTINATION") ? ArrowPlacement.DESTINATION
                    : variant.name().endsWith("LOCAL_ARROWS") ? ArrowPlacement.AROUND_MOUSE
                    : ArrowPlacement.AROUND_LABYRINTH;
                assertThat(variant.arrows()).as(variant.name()).isEqualTo(expected);
            }
        }
    }
}
