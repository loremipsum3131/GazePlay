package net.gazeplay.games.towerdefense;

import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Labeled;
import javafx.scene.text.Text;
import net.gazeplay.games.towerdefense.logic.TileMap;
import net.gazeplay.games.towerdefense.logic.Tower;
import net.gazeplay.sdk.BackgroundStyle;
import net.gazeplay.sdk.Settings;
import net.gazeplay.sdk.testkit.FxToolkit;
import net.gazeplay.sdk.testkit.GameHarness;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Plays Tower Defense for real with a simulated gaze, for both maps, then checks that nothing leaks: towers built
 * and sold from the selection disc, a wave sent, the blizzard, the "not enough money" message.
 */
@Tag("fx")
class TowerDefenseGameSmokeTest {

    private static final Settings FAST = new Settings(Duration.ofMillis(400), 1, 0, 0, true, BackgroundStyle.DARK, 100,
        Locale.ENGLISH);
    private static final Duration FIXATION = Duration.ofMillis(700);
    private static final Duration WAIT = Duration.ofSeconds(10);

    @ParameterizedTest
    @EnumSource(TowerDefenseVariant.class)
    void buildSellAndSendAWave(TowerDefenseVariant variant) {
        TileMap.Tile spot = variant.map().turrets().getFirst();
        String spotId = TowerDefenseBoard.SPOT_ID + spot.column() + "-" + spot.row();
        try (GameHarness harness = GameHarness.launch(TowerDefenseGame.class, variant, FAST)) {
            assertThat(text(harness, TowerDefenseBoard.LIFE_ID)).isEqualTo("10/10");
            assertThat(text(harness, TowerDefenseBoard.MONEY_ID)).isEqualTo("50.0");
            assertThat(text(harness, TowerDefenseBoard.WAVE_ID)).isEqualTo("0");
            // v1 text (the English and French columns of the v1 translation were swapped).
            assertThat(text(harness, TowerDefenseBoard.WAVE_BUTTON_ID)).isEqualTo("Envoyer la vague suivante");

            // A spot: the selection disc with the four towers; the basic tower costs 25.
            harness.fixate(node -> spotId.equals(node.getId()), FIXATION);
            assertThat(exists(harness, TowerDefenseBoard.SELECTION_ID)).isTrue();
            harness.fixate(node -> (TowerDefenseBoard.TOWER_ICON_ID + Tower.Kind.BASIC).equals(node.getId()),
                FIXATION);
            assertThat(text(harness, TowerDefenseBoard.MONEY_ID)).isEqualTo("25.0");
            assertThat(exists(harness, TowerDefenseBoard.SELECTION_ID)).isFalse();
            harness.lookAway();

            // The same spot again: the sell icon and the tower's figures; selling refunds it.
            harness.fixate(node -> spotId.equals(node.getId()), FIXATION);
            assertThat(exists(harness, TowerDefenseBoard.SELL_ID)).isTrue();
            assertThat(exists(harness, TowerDefenseBoard.TOWER_ICON_ID + Tower.Kind.BASIC)).isFalse();
            assertThat(messages(harness)).containsExactly("Dégâts : 5.0\nPortée : 3 unités\nVitesse : 0.08");
            harness.fixate(node -> TowerDefenseBoard.SELL_ID.equals(node.getId()), FIXATION);
            assertThat(text(harness, TowerDefenseBoard.MONEY_ID)).isEqualTo("50.0");
            harness.lookAway();

            // Leaving the disc closes it.
            harness.fixate(node -> spotId.equals(node.getId()), FIXATION);
            assertThat(exists(harness, TowerDefenseBoard.SELECTION_ID)).isTrue();
            harness.lookAway();
            assertThat(exists(harness, TowerDefenseBoard.SELECTION_ID)).isFalse();

            // The next wave: the button hides until its five enemies have come.
            harness.fixate(node -> TowerDefenseBoard.WAVE_BUTTON_ID.equals(node.getId()), FIXATION);
            harness.lookAway();
            assertThat(text(harness, TowerDefenseBoard.WAVE_ID)).isEqualTo("1");
            assertThat(visible(harness, TowerDefenseBoard.WAVE_BUTTON_ID)).isFalse();
            harness.waitUntil(() -> visible(harness, TowerDefenseBoard.WAVE_BUTTON_ID), WAIT,
                "the end of the wave");
            assertThat(text(harness, TowerDefenseBoard.LIFE_ID)).isEqualTo("10/10");
            assertThat(harness.ended()).isFalse();
        }
    }

    @Test
    void notEnoughMoneyAndTheBlizzard() {
        List<TileMap.Tile> spots = TileMap.one().turrets();
        String first = TowerDefenseBoard.SPOT_ID + spots.get(0).column() + "-" + spots.get(0).row();
        String second = TowerDefenseBoard.SPOT_ID + spots.get(1).column() + "-" + spots.get(1).row();
        try (GameHarness harness = GameHarness.launch(TowerDefenseGame.class, TowerDefenseVariant.MAP_ONE, FAST)) {
            harness.fixate(node -> first.equals(node.getId()), FIXATION);
            harness.fixate(node -> (TowerDefenseBoard.TOWER_ICON_ID + Tower.Kind.DOUBLE).equals(node.getId()),
                FIXATION);
            harness.lookAway();
            assertThat(text(harness, TowerDefenseBoard.MONEY_ID)).isEqualTo("0.0");

            harness.fixate(node -> second.equals(node.getId()), FIXATION);
            harness.fixate(node -> (TowerDefenseBoard.TOWER_ICON_ID + Tower.Kind.BASIC).equals(node.getId()),
                FIXATION);
            harness.lookAway();
            assertThat(text(harness, TowerDefenseBoard.MONEY_ID)).isEqualTo("0.0");
            assertThat(messages(harness)).containsExactly("Pas assez d'argent");

            // The blizzard covers the screen for 5 s; meanwhile, and until its cooldown ends, it cannot be used.
            harness.fixate(node -> TowerDefenseBoard.BLIZZARD_ID.equals(node.getId()), FIXATION);
            harness.lookAway();
            assertThat(exists(harness, TowerDefenseBoard.BLIZZARD_GIF_ID)).isTrue();
            assertThat(exists(harness, TowerDefenseBoard.COOLDOWN_ID)).isTrue();
            harness.waitUntil(() -> !exists(harness, TowerDefenseBoard.BLIZZARD_GIF_ID), WAIT, "the blizzard's end");
            assertThat(exists(harness, TowerDefenseBoard.COOLDOWN_ID)).isTrue();
            harness.fixate(node -> TowerDefenseBoard.BLIZZARD_ID.equals(node.getId()), FIXATION);
            harness.lookAway();
            assertThat(exists(harness, TowerDefenseBoard.BLIZZARD_GIF_ID)).isFalse();
        }
    }

    // Separate methods: no reference to the game's nodes stays on the test's stack while close() checks leaks.

    private static String text(GameHarness harness, String id) {
        return FxToolkit.call(() -> ((Labeled) harness.context().root().lookup("#" + id)).getText());
    }

    private static boolean exists(GameHarness harness, String id) {
        return FxToolkit.call(() -> harness.context().root().lookup("#" + id) != null);
    }

    private static boolean visible(GameHarness harness, String id) {
        return FxToolkit.call(() -> harness.context().root().lookup("#" + id).isVisible());
    }

    private static List<String> messages(GameHarness harness) {
        return FxToolkit.call(() -> {
            List<String> found = new ArrayList<>();
            collectMessages(harness.context().root(), found);
            return found;
        });
    }

    private static void collectMessages(Node node, List<String> found) {
        if (node instanceof Text text && text.getStyleClass().contains(TowerDefenseBoard.MESSAGE_STYLE)) {
            found.add(text.getText());
        }
        if (node instanceof Parent parent) {
            for (Node child : parent.getChildrenUnmodifiable()) {
                collectMessages(child, found);
            }
        }
    }
}
