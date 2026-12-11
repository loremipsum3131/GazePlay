package net.gazeplay.core.i18n;

import net.gazeplay.sdk.Translations;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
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

    private static final Logger log = LoggerFactory.getLogger(BundleTranslations.class);
    private static final ResourceBundle.Control NO_SYSTEM_FALLBACK =
        ResourceBundle.Control.getNoFallbackControl(ResourceBundle.Control.FORMAT_PROPERTIES);

    private final List<ResourceBundle> bundles;
    private final Locale locale;
    private final Set<String> reportedMissing = ConcurrentHashMap.newKeySet();

    private BundleTranslations(List<ResourceBundle> bundles, Locale locale) {
        this.bundles = List.copyOf(bundles);
        this.locale = locale;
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
        return new BundleTranslations(bundles, locale);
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

    /** Whether {@code key} exists in one of the bundles. */
    public boolean has(String key) {
        return bundles.stream().anyMatch(bundle -> bundle.containsKey(key));
    }
}
