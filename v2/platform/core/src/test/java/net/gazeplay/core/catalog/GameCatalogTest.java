package net.gazeplay.core.catalog;

import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameDescriptor;
import org.junit.jupiter.api.Test;

import java.util.List;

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
        assertThat(game.categories()).containsExactly(GameCategory.SELECTION);
        assertThat(game.priority()).isZero();
        assertThat(game.absolutePriority()).isZero();
    }

    @Test
    void readsSeveralCategoriesAndTheMenuPriorities() {
        GameCatalog catalog = GameCatalog.discover(getClass().getClassLoader());

        GameDescriptor game = catalog.find("multi-game").orElseThrow();
        assertThat(game.categories()).containsExactly(GameCategory.MEMORIZATION, GameCategory.SELECTION);
        assertThat(game.category()).as("main category").isEqualTo(GameCategory.MEMORIZATION);
        assertThat(game.isIn(GameCategory.SELECTION)).isTrue();
        assertThat(game.isIn(GameCategory.LITERACY)).isFalse();
        assertThat(game.priority()).isEqualTo(3);
        assertThat(game.absolutePriority()).isEqualTo(1);
        assertThat(catalog.games().get(0)).as("absolute priority first").isEqualTo(game);
    }

    @Test
    void groupsTheVariantsInTheOrderOfTheirFirstVariant() {
        GameDescriptor grouped = GameCatalog.discover(getClass().getClassLoader()).find("grouped-game").orElseThrow();

        assertThat(grouped.variantGroups()).containsExactly("CLASSIC", "SHRINK");
        assertThat(grouped.variantsOf("CLASSIC")).containsExactly(GroupedGame.Level.CLASSIC_2, GroupedGame.Level.CLASSIC_3);
        assertThat(grouped.variantsOf("SHRINK")).containsExactly(GroupedGame.Level.SHRINK_2);
    }

    @Test
    void ungroupedVariantsHaveNoGroup() {
        GameDescriptor game = GameCatalog.discover(getClass().getClassLoader()).find("test-game").orElseThrow();

        assertThat(game.variantGroups()).isEmpty();
        assertThat(game.variantsOf("any")).isEqualTo(game.variants());
    }

    @Test
    void rejectsADescriptorWithoutCategoryOrWithARepeatedOne() {
        List<Enum<?>> variants = List.of(TestGame.Level.EASY);
        assertThatThrownBy(() -> new GameDescriptor("x", "", List.of(), TestGame.class, variants, "", 0, 0))
            .hasMessageContaining("at least one category");
        List<GameCategory> repeated = List.of(GameCategory.SELECTION, GameCategory.SELECTION);
        assertThatThrownBy(() -> new GameDescriptor("x", "", repeated, TestGame.class, variants, "", 0, 0))
            .hasMessageContaining("Repeated category");
    }
}
