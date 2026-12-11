package net.gazeplay.core.catalog;

import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameDescriptor;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GameCatalogTest {

    @Test
    void discoversGamesRegisteredByTheProcessorWithoutInstantiatingThem() {
        GameCatalog catalog = GameCatalog.discover(getClass().getClassLoader());

        GameDescriptor game = catalog.find("test-game").orElseThrow();
        assertThat(game.category()).isEqualTo(GameCategory.SELECTION);
        assertThat(game.variants()).containsExactly(TestGame.Level.EASY, TestGame.Level.HARD);
        assertThat(game.resourceRoot()).isEqualTo("games/test-game/");
        assertThat(game.resourceRoots()).containsExactly("games/test-game/");
        assertThat(game.variant("hard")).isEqualTo(TestGame.Level.HARD);
        assertThatThrownBy(() -> game.variant("medium")).hasMessageContaining("EASY");
    }
}
