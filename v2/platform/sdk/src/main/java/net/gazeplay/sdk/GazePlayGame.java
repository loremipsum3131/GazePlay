package net.gazeplay.sdk;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Declares a game. The annotation processor of the SDK registers the class (no other file to edit) and
 * checks it at compile time; the application reads this annotation to build its menu without
 * instantiating the game.
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface GazePlayGame {

    /**
     * Stable identifier: lower-case letters, digits and dashes ({@code bubbles}, {@code where-is-it-animal}).
     * It is the module directory name, or starts with it followed by a dash when a module holds several
     * games. It names the resource folder {@code games/<id>/}, the statistics and the {@code --game}
     * command-line option, so it must never change once released.
     */
    String id();

    /** Name of the game in v1 ({@code nameCode}, e.g. {@code ColoredBubbles}), for statistics and replays. */
    String legacyName() default "";

    /**
     * Menu categories, one or several (v1 {@code GameSummary.categories}): {@code category = GameCategory.SELECTION}
     * or {@code category = {GameCategory.SELECTION, GameCategory.MEMORIZATION}}. The menu shows the game in each of
     * them. The first one is the game's main category. Must not be empty nor repeat a category (checked by the
     * annotation processor).
     */
    GameCategory[] category();

    /**
     * v1 {@code GameSummary.priority}: within a category, games with a higher priority come first, then by name.
     * Default 0.
     */
    int priority() default 0;

    /**
     * v1 {@code GameSummary.absolutePriority}: games with a higher absolute priority come first, whatever their
     * priority and name. Default 0.
     */
    int absolutePriority() default 0;

    /** Enum of the game's variants, or {@link NoVariant} for a game without variants. */
    Class<? extends Enum<?>> variants() default NoVariant.class;

    /**
     * For a second game of a module ({@code bubbles-portrait}): the module name ({@code bubbles}), whose
     * folder {@code games/<module>/} provides the resources and texts (variant names, sounds, thumbnail...)
     * this game does not have in its own folder. Empty: the game only uses its own folder. Checked by the
     * annotation processor.
     */
    String sharesResourcesWith() default "";
}
