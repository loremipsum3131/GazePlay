package net.gazeplay.core.i18n;

import net.gazeplay.sdk.Translations;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.MissingResourceException;
import java.util.ResourceBundle;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Translations from UTF-8 {@code .properties} bundles, looked up in order (for example the game's bundle,
 * then the application's common bundle). The base bundle (no suffix) is English, and a missing language
 * falls back to it, never to the operating system's language.
 * <p>
 * A text used with arguments goes through {@link MessageFormat}: it must write a single quote as {@code ''}.
 * A text used without arguments is returned exactly as written.
 */
public final class BundleTranslations implements Translations {

    /** Common texts of the application. */
    public static final String COMMON_BUNDLE = "net.gazeplay.core.i18n.messages";

    /**
     * Languages of GazePlay (those of v1, ISO 639-1): English, the base texts, first. A bundle in another language
     * is {@code messages_<language>.properties}.
     */
    public static final List<String> LANGUAGES = List.of("en", "ar", "be", "de", "el", "es", "fi", "fr", "hi", "hr",
        "id", "it", "ja", "ms", "nl", "pl", "pt", "ru", "sq", "vi", "zh");

    private static final Logger log = LoggerFactory.getLogger(BundleTranslations.class);
    private static final ResourceBundle.Control NO_SYSTEM_FALLBACK =
        ResourceBundle.Control.getNoFallbackControl(ResourceBundle.Control.FORMAT_PROPERTIES);

    private final List<ResourceBundle> bundles;
    private final Locale locale;
    private final ClassLoader loader;
    private final List<String> baseNames;
    private final Set<String> reportedMissing = ConcurrentHashMap.newKeySet();
    /** Files of every language, read on demand by {@link #inAllLanguages}, by resource path. */
    private final Map<String, Optional<Properties>> languageFiles = new HashMap<>();

    private BundleTranslations(List<ResourceBundle> bundles, Locale locale, ClassLoader loader, List<String> baseNames) {
        this.bundles = List.copyOf(bundles);
        this.locale = locale;
        this.loader = loader;
        this.baseNames = List.copyOf(baseNames);
    }

    /**
     * Loads the bundles named {@code baseNames} (in lookup order) for {@code locale}; missing bundles are
     * skipped.
     */
    public static BundleTranslations load(ClassLoader loader, Locale locale, String... baseNames) {
        List<ResourceBundle> bundles = new ArrayList<>();
        for (String baseName : baseNames) {
            try {
                bundles.add(ResourceBundle.getBundle(baseName, locale, loader, NO_SYSTEM_FALLBACK));
            } catch (MissingResourceException e) {
                log.warn("No translations {} for {}", baseName, locale);
            }
        }
        return new BundleTranslations(bundles, locale, loader, List.of(baseNames));
    }

    /** Bundle base name of a game, from its resource root ({@code games/bubbles/}). */
    public static String gameBundle(String resourceRoot) {
        return resourceRoot.replace('/', '.') + "i18n.messages";
    }

    /**
     * Texts of a game: its bundles, most specific first (a game of a module also finds the texts shared by
     * the module, such as variant names), then the application's common bundle.
     */
    public static BundleTranslations forGame(ClassLoader loader, Locale locale, List<String> resourceRoots) {
        List<String> names = new ArrayList<>();
        resourceRoots.forEach(root -> names.add(gameBundle(root)));
        names.add(COMMON_BUNDLE);
        return load(loader, locale, names.toArray(String[]::new));
    }

    @Override
    public String text(String key, Object... arguments) {
        for (ResourceBundle bundle : bundles) {
            if (bundle.containsKey(key)) {
                String pattern = bundle.getString(key);
                return arguments.length == 0 ? pattern : new MessageFormat(pattern, locale).format(arguments);
            }
        }
        if (reportedMissing.add(key)) {
            log.warn("Missing translation {} ({})", key, locale);
        }
        return "!" + key + "!";
    }

    /**
     * The text of {@code key} in each of {@link #LANGUAGES}, from the first bundle (in lookup order) whose file in
     * that very language defines it: a language never borrows the English text.
     */
    @Override
    public synchronized Map<Locale, String> inAllLanguages(String key) {
        Map<Locale, String> texts = new LinkedHashMap<>();
        for (String language : LANGUAGES) {
            String suffix = language.equals("en") ? "" : "_" + language;
            for (String baseName : baseNames) {
                Optional<Properties> file = languageFiles.computeIfAbsent(
                    baseName.replace('.', '/') + suffix + ".properties", this::readLanguageFile);
                if (file.isPresent() && file.get().containsKey(key)) {
                    texts.put(Locale.of(language), file.get().getProperty(key));
                    break;
                }
            }
        }
        return Collections.unmodifiableMap(texts);
    }

    private Optional<Properties> readLanguageFile(String path) {
        try (InputStream in = loader.getResourceAsStream(path)) {
            if (in == null) {
                return Optional.empty();
            }
            Properties properties = new Properties();
            properties.load(new InputStreamReader(in, StandardCharsets.UTF_8));
            return Optional.of(properties);
        } catch (IOException | IllegalArgumentException e) {
            log.warn("Cannot read the translations {}", path, e);
            return Optional.empty();
        }
    }

    /** Whether {@code key} exists in one of the bundles. */
    public boolean has(String key) {
        return bundles.stream().anyMatch(bundle -> bundle.containsKey(key));
    }
}
