package net.gazeplay.core.session;

import javafx.scene.image.Image;
import net.gazeplay.sdk.testkit.FxToolkit;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/** The image cache of a game is bounded in memory, not in number of images. */
@Tag("fx")
class ClasspathAssetsCacheTest {

    @TempDir
    Path resources;

    @Test
    void largeImagesAreEvictedLeastRecentlyUsedFirst() throws IOException {
        Path folder = Files.createDirectories(resources.resolve("games/big/images"));
        for (String name : new String[] {"a", "b", "c"}) {
            ImageIO.write(new BufferedImage(8, 6, BufferedImage.TYPE_INT_RGB), "png", folder.resolve(name + ".png").toFile());
        }
        try (URLClassLoader loader = new URLClassLoader(new URL[] {resources.toUri().toURL()}, null)) {
            ClasspathAssets assets = new ClasspathAssets(loader, "games/big/");
            // 4000 x 3000 x 4 bytes = 48 MB each: three do not fit in 128 MB.
            Image a = FxToolkit.call(() -> assets.image("images/a.png", 4000, 3000));
            FxToolkit.call(() -> assets.image("images/b.png", 4000, 3000));
            assertThat(FxToolkit.call(() -> assets.image("images/a.png", 4000, 3000))).as("cached").isSameAs(a);
            FxToolkit.call(() -> assets.image("images/c.png", 4000, 3000));

            // a was used more recently than b: b goes.
            assertThat(assets.isCached("images/a.png@4000.0x3000.0")).isTrue();
            assertThat(assets.isCached("images/b.png@4000.0x3000.0")).isFalse();
            assertThat(assets.cachedBytes()).isLessThanOrEqualTo(ClasspathAssets.CACHE_BYTES);
        }
    }
}
