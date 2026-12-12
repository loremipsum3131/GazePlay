package net.gazeplay.app;

import net.gazeplay.core.catalog.GameCatalog;
import net.gazeplay.core.i18n.BundleTranslations;
import net.gazeplay.sdk.GameDescriptor;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Every English text of the application, of the GazePlay 1.x bridge and of every game (all the game modules are on
 * this module's class path) exists in the languages of the website: French, Spanish and German.
 * <p>
 * Only exception: a language-neutral text (a number or a grid size such as {@code 2x3}), which the English file
 * provides to every language.
 */
class TranslationsCompletenessTest {

    /** Languages that must be complete. The other GazePlay languages are kept but may lack texts. */
    private static final List<String> REQUIRED = List.of("fr", "es", "de");
    /** Same text in every language. */
    private static final Pattern NEUTRAL = Pattern.compile("\\d+([x×]\\d+)?");
    private static final Pattern ARGUMENT = Pattern.compile("\\{(\\d+)");
    /** Texts of the GazePlay 1.x bridge (net.gazeplay.legacy.LegacyCatalog.NAMES). */
    private static final String LEGACY_BUNDLE = "net.gazeplay.legacy.i18n.messages";

    private final ClassLoader loader = getClass().getClassLoader();

    @Test
    void everyGameFolderHasItsEnglishTexts() {
        List<String> missing = new ArrayList<>();
        for (String baseName : gameBundles()) {
            if (read(baseName, "").isEmpty()) {
                missing.add(baseName);
            }
        }
        // A missing bundle is skipped with a warning at each game start (BundleTranslations.load).
        assertThat(missing).as("bundles without messages.properties").isEmpty();
    }

    @Test
    void everyTextExistsInFrenchSpanishAndGerman() {
        Set<String> baseNames = new TreeSet<>(gameBundles());
        baseNames.add(BundleTranslations.COMMON_BUNDLE);
        baseNames.add(LEGACY_BUNDLE);
        List<String> problems = new ArrayList<>();
        for (String baseName : baseNames) {
            Properties english = read(baseName, "").orElse(new Properties());
            for (String language : REQUIRED) {
                Properties translated = read(baseName, "_" + language).orElse(new Properties());
                for (String key : english.stringPropertyNames()) {
                    String source = english.getProperty(key);
                    String text = translated.getProperty(key, "");
                    if (text.isBlank()) {
                        if (!NEUTRAL.matcher(source.strip()).matches()) {
                            problems.add(baseName + " [" + language + "] " + key + " missing");
                        }
                    } else if (!arguments(source).equals(arguments(text))) {
                        problems.add(baseName + " [" + language + "] " + key + " arguments differ from English");
                    }
                }
            }
        }
        assertThat(problems).isEmpty();
    }

    /** Bundles of the games, module bundles shared by several games included. */
    private Set<String> gameBundles() {
        List<GameDescriptor> games = GameCatalog.discover(loader).games();
        assertThat(games).as("games on the class path").hasSizeGreaterThan(50);
        Set<String> names = new TreeSet<>();
        games.forEach(game -> game.resourceRoots().forEach(root -> names.add(BundleTranslations.gameBundle(root))));
        return names;
    }

    /**
     * {@link MessageFormat} arguments of a text: those written and those {@code MessageFormat} actually sees (a
     * single quote that is not doubled hides the arguments after it).
     */
    private static Set<String> arguments(String text) {
        Set<String> found = new TreeSet<>();
        Matcher matcher = ARGUMENT.matcher(text);
        while (matcher.find()) {
            found.add(matcher.group(1));
        }
        if (!found.isEmpty()) {
            found.add("formats=" + new MessageFormat(text).getFormatsByArgumentIndex().length);
        }
        return found;
    }

    private Optional<Properties> read(String baseName, String suffix) {
        String path = baseName.replace('.', '/') + suffix + ".properties";
        try (InputStream in = loader.getResourceAsStream(path)) {
            if (in == null) {
                return Optional.empty();
            }
            Properties properties = new Properties();
            properties.load(new InputStreamReader(in, StandardCharsets.UTF_8));
            return Optional.of(properties);
        } catch (IOException e) {
            throw new UncheckedIOException(path, e);
        }
    }
}
