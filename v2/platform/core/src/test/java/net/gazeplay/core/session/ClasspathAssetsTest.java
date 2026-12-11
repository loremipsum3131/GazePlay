package net.gazeplay.core.session;

import org.junit.jupiter.api.Test;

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
}
