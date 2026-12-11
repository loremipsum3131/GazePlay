package net.gazeplay.core.session;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ClasspathAssetsTest {

    private final ClasspathAssets assets = new ClasspathAssets(getClass().getClassLoader(), "games/test-game/");

    @Test
    void resolvesPathsInsideTheGameFolder() {
        assertThat(assets.url("i18n/messages.properties")).endsWith("games/test-game/i18n/messages.properties");
    }

    @Test
    void rejectsPathsLeavingTheGameFolder() {
        assertThatThrownBy(() -> assets.url("../other/secret.png")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> assets.url("/etc/passwd")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void missingResourceIsAClearError() {
        assertThatThrownBy(() -> assets.url("images/none.png")).hasMessageContaining("games/test-game/images/none.png");
    }

    @Test
    void searchesTheGameFolderFirstThenTheModuleFolder() {
        ClasspathAssets extra = new ClasspathAssets(getClass().getClassLoader(),
            List.of("games/test-game-extra/", "games/test-game/"));

        assertThat(extra.url("notes.txt")).endsWith("games/test-game-extra/notes.txt");
        assertThat(extra.url("shared.txt")).endsWith("games/test-game/shared.txt");
        assertThatThrownBy(() -> extra.url("none.txt")).hasMessageContaining("games/test-game-extra/none.txt")
            .hasMessageContaining("games/test-game/");
        assertThatThrownBy(() -> extra.url("../test-game/shared.txt")).isInstanceOf(IllegalArgumentException.class);
    }
}
