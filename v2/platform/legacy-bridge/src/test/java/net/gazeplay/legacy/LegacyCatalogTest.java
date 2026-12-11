package net.gazeplay.legacy;

import net.gazeplay.sdk.GameCategory;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LegacyCatalogTest {

    @Test
    void theShippedCatalogListsEveryV1GameWithItsTranslatedName() {
        LegacyCatalog catalog = LegacyCatalog.load();

        assertThat(catalog.games()).hasSize(75);
        LegacyGame ninja = catalog.find("ninja").orElseThrow();
        assertThat(ninja.category()).isEqualTo(GameCategory.ACTION_REACTION);
        // Several categories, as the v1 menu.
        assertThat(catalog.find("MemoryNumbers").orElseThrow().categories()).containsExactly(GameCategory.SELECTION,
            GameCategory.MEMORIZATION, GameCategory.LOGIC_MATHS, GameCategory.LITERACY);
        assertThat(ninja.thumbnail()).isEqualTo("data/common/Thumbnails/ninja.png");
        assertThat(LegacyCatalog.name(catalog.find("Math101: Addition").orElseThrow(), Locale.FRENCH))
            .isEqualTo("Apprends les Maths : Additions");
        // Untranslated language: English, never the system language.
        assertThat(LegacyCatalog.name(ninja, Locale.of("xx"))).isEqualTo(LegacyCatalog.name(ninja, Locale.ENGLISH));
    }

    @Test
    void portedGamesAreLeftOut() {
        LegacyCatalog remaining = LegacyCatalog.load().without(List.of("coloredbubbles", "Creampie"));

        assertThat(remaining.find("ColoredBubbles")).isEmpty();
        assertThat(remaining.find("Creampie")).isEmpty();
        assertThat(remaining.find("PortraitBubbles")).isPresent();
        assertThat(remaining.games()).hasSize(73);
    }

    @Test
    void gamesFollowTheV1MenuOrder() {
        LegacyCatalog catalog = LegacyCatalog.parse("""
            B\tSELECTION\tdata/b.png\t0\t0
            A\tSELECTION\tdata/a.png\t0\t0
            C\tSELECTION\tdata/c.png\t0\t5
            D\tSELECTION\tdata/d.png\t2\t0
            E\tACTION_REACTION\tdata/e.png\t0\t0
            """);

        assertThat(catalog.games()).extracting(LegacyGame::nameCode).containsExactly("E", "D", "C", "A", "B");
    }

    @Test
    void rejectsUnsafeEntries() {
        assertThatThrownBy(() -> LegacyCatalog.parse("--help\tSELECTION\tdata/a.png\t0\t0"))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> LegacyCatalog.parse("A\tSELECTION\tdata/../../etc/passwd.png\t0\t0"))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> LegacyCatalog.parse("A\tSELECTION\t/etc/a.png\t0\t0"))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> LegacyCatalog.parse("A\tSELECTION,SELECTION\tdata/a.png\t0\t0"))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> LegacyCatalog.parse("A\t\tdata/a.png\t0\t0"))
            .isInstanceOf(IllegalArgumentException.class);
    }
}
