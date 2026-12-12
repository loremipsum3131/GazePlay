package net.gazeplay.games.whereisit;

import net.gazeplay.sdk.GazePlayGame;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/** The variants, labels and declarations of the eight games, against the v1 generators and launchers. */
class VariantsTest {

    private static final Map<Class<?>, Class<? extends Enum<?>>> GAMES = Map.of(
        WhereIsTheAnimalGame.class, AnimalVariant.class,
        WhereIsTheColorGame.class, ColorVariant.class,
        WhereIsTheFlagGame.class, FlagVariant.class,
        WhereIsTheLetterGame.class, LetterVariant.class,
        WhereIsTheNumberGame.class, NumberVariant.class,
        WhereIsTheShapeGame.class, ShapeVariant.class,
        WhereIsTheSoundGame.class, SoundVariant.class,
        FindTheOddOneOutGame.class, OddOneOutVariant.class);

    @Test
    void theGamesKeepTheirV1Names() {
        Map<String, String> legacyNames = GAMES.keySet().stream()
            .map(game -> game.getAnnotation(GazePlayGame.class))
            .collect(Collectors.toMap(GazePlayGame::id, GazePlayGame::legacyName));
        assertThat(legacyNames).containsOnly(
            Map.entry("whereisit-animal", "WhereIsTheAnimal"),
            Map.entry("whereisit-color", "WhereIsTheColor"),
            Map.entry("whereisit-flag", "WhereIsTheFlag"),
            Map.entry("whereisit-letter", "WhereIsTheLetter"),
            Map.entry("whereisit-number", "WhereIsTheNumber"),
            Map.entry("whereisit-shape", "WhereIsTheShape"),
            Map.entry("whereisit-sound", "WhereIsTheSound"),
            Map.entry("whereisit-odd-one-out", "FindTheOddOneOut"));
        for (Map.Entry<Class<?>, Class<? extends Enum<?>>> game : GAMES.entrySet()) {
            GazePlayGame declaration = game.getKey().getAnnotation(GazePlayGame.class);
            assertThat(declaration.variants()).isEqualTo(game.getValue());
            assertThat(declaration.sharesResourcesWith()).isEqualTo("whereisit");
            for (WhereIsItVariant variant : variants(game.getValue())) {
                assertThat(variant.type().gameId()).as(variant.toString()).isEqualTo(declaration.id());
            }
        }
    }

    @Test
    void theVariantsAreTheV1OnesInTheV1Order() {
        assertThat(describe(AnimalVariant.class)).startsWith("1x2 ANIMALS_FARM", "2x2 ANIMALS_FARM",
            "2x3 ANIMALS_FARM", "3x2 ANIMALS_FARM", "3x3 ANIMALS_FARM", "1x2 ANIMALS_FOREST")
            .endsWith("3x3 ANIMALS_ALL", "1x2 ANIMALS_DYNAMIC").hasSize(31);
        assertThat(describe(ColorVariant.class)).startsWith("1x2 COLORS_EASY", "2x2 COLORS_EASY", "2x3 COLORS_EASY",
            "3x2 COLORS_EASY", "1x2 COLORS_NORMAL").hasSize(14);
        assertThat(describe(FlagVariant.class)).startsWith("1x2 FLAGS_MOST_FAMOUS").endsWith("3x3 FLAGS_ALL")
            .hasSize(30);
        assertThat(describe(LetterVariant.class)).startsWith("1x2 LETTERS_VOWELS", "2x2 LETTERS_VOWELS",
            "2x3 LETTERS_VOWELS", "3x2 LETTERS_VOWELS", "1x2 LETTERS_CONSONANTS").hasSize(14);
        assertThat(describe(NumberVariant.class)).containsExactly("1x2 NUMBERS", "2x2 NUMBERS", "2x3 NUMBERS",
            "3x2 NUMBERS", "3x3 NUMBERS");
        assertThat(describe(ShapeVariant.class)).startsWith("1x2 SHAPES_EASY").endsWith("3x3 SHAPES_HARD")
            .hasSize(14);
        assertThat(describe(SoundVariant.class)).startsWith("1x2 SOUNDS_ANIMALS").endsWith("3x3 SOUNDS_ALL")
            .hasSize(15);
        assertThat(describe(OddOneOutVariant.class)).containsExactly("2x2 FIND_ODD", "2x3 FIND_ODD", "3x2 FIND_ODD",
            "3x3 FIND_ODD");
        // v1: the first number is the number of rows.
        assertThat(AnimalVariant.FARM_2X3.rows()).isEqualTo(2);
        assertThat(AnimalVariant.FARM_2X3.columns()).isEqualTo(3);
    }

    @Test
    void everyVariantHasItsV1Label() throws IOException {
        for (Map.Entry<Class<?>, Class<? extends Enum<?>>> game : GAMES.entrySet()) {
            String id = game.getKey().getAnnotation(GazePlayGame.class).id();
            Properties english = texts(id, "");
            Properties french = texts(id, "_fr");
            for (Enum<?> constant : game.getValue().getEnumConstants()) {
                WhereIsItVariant variant = (WhereIsItVariant) constant;
                String label = english.getProperty("variant." + constant.name());
                assertThat(label).as(id + " " + constant).startsWith(variant.rows() + "x" + variant.columns());
                if (constant.name().startsWith("GRID_")) {
                    assertThat(label).isEqualTo(variant.rows() + "x" + variant.columns());
                } else {
                    assertThat(french.getProperty("variant." + constant.name())).as(id + " " + constant)
                        .startsWith(variant.rows() + "x" + variant.columns() + " ");
                }
            }
            assertThat(english.getProperty("game.description")).isNotBlank();
            assertThat(french.getProperty("game.description")).isNotBlank();
            assertThat(english.getProperty("variant.title")).isEqualTo("Choose a Game Variant");
        }
        assertThat(texts("whereisit-animal", "").getProperty("variant.ALL_ANIMALS_3X2")).isEqualTo("3x2 All animals");
        assertThat(texts("whereisit-animal", "_fr").getProperty("variant.FARM_1X2")).isEqualTo("1x2 Ferme");
        assertThat(texts("whereisit-flag", "").getProperty("variant.MOST_FAMOUS_2X2")).isEqualTo("2x2 Most famous");
    }

    @Test
    void theCustomizedGameKeepsItsV1NameGridsAndFolder() throws IOException {
        GazePlayGame declaration = WhereIsItCustomGame.class.getAnnotation(GazePlayGame.class);
        assertThat(declaration.id()).isEqualTo("whereisit-custom");
        assertThat(declaration.legacyName()).isEqualTo("WhereIsIt");
        assertThat(declaration.sharesResourcesWith()).isEqualTo("whereisit");
        assertThat(declaration.variants()).isEqualTo(CustomVariant.class);
        // v1 WhereIsItGameVariantGenerator: 1x2, 2x2, 2x3, 3x2, 3x3 (rows first), one tab each.
        assertThat(Arrays.stream(CustomVariant.values()).map(v -> v.rows() + "x" + v.columns()).toList())
            .containsExactly("1x2", "2x2", "2x3", "3x2", "3x3");
        Properties english = texts("whereisit-custom", "");
        for (CustomVariant variant : CustomVariant.values()) {
            assertThat(english.getProperty("group." + variant.group()))
                .isEqualTo(variant.rows() + "x" + variant.columns());
            assertThat(variant.userFolder()).isEqualTo("whereisit");
            assertThat(variant.legacyFolderSetting()).isEqualTo("WHERE_IS_IT_DIR");
        }
        assertThat(net.gazeplay.sdk.GameDescriptor.of(WhereIsItCustomGame.class).variantGroups())
            .containsExactly("1X2", "2X2", "2X3", "3X2", "3X3");
        assertThat(english.getProperty("game.name")).isEqualTo("Where is it?");
        assertThat(texts("whereisit-custom", "_fr").getProperty("game.name")).isEqualTo("Où est-ce ?");
        assertThat(texts("whereisit-custom", "_fr").getProperty("game.description")).isNotBlank();
        assertThat(english.getProperty("variant.title")).isEqualTo("Choose a Game Variant");
    }

    private static List<String> describe(Class<? extends Enum<?>> variants) {
        return variants(variants).stream().map(v -> v.rows() + "x" + v.columns() + " " + v.type()).toList();
    }

    private static List<WhereIsItVariant> variants(Class<? extends Enum<?>> variants) {
        return Arrays.stream(variants.getEnumConstants()).map(WhereIsItVariant.class::cast).toList();
    }

    private static Properties texts(String id, String suffix) throws IOException {
        Properties properties = new Properties();
        try (InputStream in = VariantsTest.class.getResourceAsStream("/games/" + id + "/i18n/messages" + suffix
            + ".properties")) {
            assertThat(in).as(id + suffix).isNotNull();
            try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                properties.load(reader);
            }
        }
        return properties;
    }
}
