package net.gazeplay.games.whereisit.logic;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.SplittableRandom;
import java.util.random.RandomGenerator;

import static org.assertj.core.api.Assertions.assertThat;

class RoundPlannerTest {

    private static final Optional<String> ENGLISH = Optional.of("eng");

    @Test
    void theV1VariantFilterMatchesSubstringsOfTheResourcePath() {
        // Exactly the folders listed in variants.json.
        assertThat(names(RoundPlanner.folders(GameType.COLORS_EASY, 1)))
            .containsExactly("black", "blue", "green", "red", "white", "yellow");
        assertThat(names(RoundPlanner.folders(GameType.SHAPES_EASY, 1)))
            .containsExactly("oval", "rectangle", "rhombus", "round", "square", "triangle");
        // "pig" and "horse" also select "pigeon" and "seahorse" (v1 String.contains).
        assertThat(names(RoundPlanner.folders(GameType.ANIMALS_FARM, 1)))
            .containsExactly("bee", "cat", "chicken", "cow", "dog", "donkey", "horse", "pig", "pigeon", "rabbit",
                "seahorse", "sheep");
        // The v1 typo "greater flamingo" is corrected: 9 birds, enough for "3x3 Birds".
        assertThat(names(RoundPlanner.folders(GameType.ANIMALS_BIRDS, 1))).contains("greaterflamingo").hasSize(9);
        assertThat(RoundPlanner.folders(GameType.ANIMALS_ALL, 1)).hasSize(50);
        // "I", "L" and "T" are in "data/whereIsTheLetter/images/": every letter variant shows the whole alphabet.
        assertThat(RoundPlanner.folders(GameType.LETTERS_VOWELS, 1)).hasSize(26);
        assertThat(RoundPlanner.folders(GameType.LETTERS_CONSONANTS, 1)).hasSize(26);
        // No variants.json: every folder.
        assertThat(RoundPlanner.folders(GameType.NUMBERS, 1)).hasSize(10);
        assertThat(RoundPlanner.folders(GameType.FIND_ODD, 1)).hasSize(6);
        assertThat(RoundPlanner.folders(GameType.SOUNDS_INSTRUMENTS, 1)).hasSize(9);
    }

    @Test
    void theDynamicVariantDrawsFromTheFoldersOfItsLevel() {
        assertThat(names(RoundPlanner.folders(GameType.ANIMALS_DYNAMIC, 1))).containsExactly("bees", "crocodiles",
            "turtles");
        assertThat(names(RoundPlanner.folders(GameType.ANIMALS_DYNAMIC, 5))).containsExactly("lions", "tigers");
        for (int level = 1; level <= LevelAdapter.MAX_LEVEL; level++) {
            assertThat(RoundPlanner.folders(GameType.ANIMALS_DYNAMIC, level)).as("level " + level).isNotEmpty();
        }
    }

    @ParameterizedTest
    @EnumSource(GameType.class)
    void everyTypeHasEnoughFoldersForNineCards(GameType type) {
        int needed = switch (type.kind()) {
            case ODD_ONE_OUT -> 2;
            case DYNAMIC -> 1;
            // v1 COLORS_EASY, SHAPES_EASY and LETTERS_VOWELS have no 3x3 variant.
            default -> type == GameType.COLORS_EASY || type == GameType.SHAPES_EASY ? 6 : 9;
        };
        assertThat(RoundPlanner.folders(type, 1)).hasSizeGreaterThanOrEqualTo(needed);
    }

    @ParameterizedTest
    @EnumSource(GameType.class)
    void aRoundHasOnePicturePerCardAndASingleAnswer(GameType type) {
        RandomGenerator random = new SplittableRandom(7);
        int cards = type == GameType.ANIMALS_DYNAMIC ? 2 : 6;
        for (int i = 0; i < 50; i++) {
            Round round = RoundPlanner.plan(type, cards, 1 + i % LevelAdapter.MAX_LEVEL, ENGLISH, random);
            assertThat(round.pictures()).hasSize(cards);
            String answer = folder(round.pictures().get(round.winner()));
            List<String> others = new ArrayList<>();
            for (int card = 0; card < cards; card++) {
                if (card != round.winner()) {
                    others.add(folder(round.pictures().get(card)));
                }
            }
            assertThat(others).doesNotContain(answer);
            switch (type.kind()) {
                case ODD_ONE_OUT -> {
                    assertThat(new HashSet<>(others)).hasSize(1);
                    assertThat(round.questionKey()).isEqualTo("question.odd");
                    assertThat(round.sound()).isEmpty();
                }
                case DYNAMIC -> {
                    assertThat(answer).isEqualTo(RoundPlanner.DYNAMIC_WINNER);
                    assertThat(new HashSet<>(others)).hasSize(1);
                    assertThat(round.questionKey()).isEqualTo("question.dynamic.cats");
                    assertThat(round.sound().orElseThrow()).matches("dynamic/sounds/eng/cats\\.[mw]\\.eng\\.mp3");
                }
                case SOUNDS -> {
                    assertThat(new HashSet<>(others)).hasSize(cards - 1);
                    assertThat(round.questionKey()).isEqualTo("question.listen");
                    assertThat(round.sound()).contains("sounds/" + name(answer) + ".mp3");
                }
                default -> {
                    assertThat(new HashSet<>(others)).hasSize(cards - 1);
                    assertThat(round.questionKey()).isEqualTo("question." + name(answer));
                    assertThat(round.sound().orElseThrow())
                        .matches("sounds/eng/" + name(answer) + "\\.[mw]\\.eng\\.mp3");
                }
            }
        }
    }

    /** v1 played no sound outside French, English and Chinese, which made "Where is the sound?" unplayable. */
    @Test
    void theSoundsOfWhereIsTheSoundArePlayedInEveryLanguage() {
        Round round = RoundPlanner.plan(GameType.SOUNDS_ANIMALS, 2, 1, Optional.empty(),
            new java.util.SplittableRandom(1));
        assertThat(round.sound()).hasValueSatisfying(path -> assertThat(path).startsWith("sounds/").endsWith(".mp3"));
    }

    @Test
    void theDrawsFollowTheV1Order() {
        RecordingRandom random = new RecordingRandom();
        Round round = RoundPlanner.plan(GameType.NUMBERS, 4, 1, ENGLISH, random);
        // Card to find, then for each card: its folder and one of its pictures, and for the answer the voice.
        assertThat(random.calls).containsExactly("int 4", "int 10", "int 1", "double", "int 9", "int 1",
            "int 8", "int 1", "int 7", "int 1");
        // Each draw returns 0 (0.0 for the voice): the first remaining folders, a woman's voice.
        assertThat(round.winner()).isZero();
        assertThat(round.pictures()).containsExactly("images/0/0-w.jpg", "images/1/1-w.jpg", "images/2/2-w.jpg",
            "images/3/3-w.jpg");
        assertThat(round.sound()).contains("sounds/eng/0.w.eng.mp3");
        assertThat(round.questionKey()).isEqualTo("question.0");
    }

    @Test
    void theOddOneOutDrawsTwoFoldersThenAPicturePerCard() {
        RecordingRandom random = new RecordingRandom();
        RoundPlanner.plan(GameType.FIND_ODD, 4, 1, ENGLISH, random);
        assertThat(random.calls).containsExactly("int 4", "int 6", "int 5", "int 8", "int 8", "int 8", "int 8");
    }

    @Test
    void spokenQuestionsExistInFrenchEnglishAndChineseOnly() {
        assertThat(RoundPlanner.voiceLanguage(Locale.FRENCH)).contains("fra");
        assertThat(RoundPlanner.voiceLanguage(Locale.ENGLISH)).contains("eng");
        assertThat(RoundPlanner.voiceLanguage(Locale.CHINESE)).contains("chn");
        assertThat(RoundPlanner.voiceLanguage(Locale.GERMAN)).isEmpty();

        // No voice drawn (same random sequence as v1), but "Where is the sound?" still plays its sound (an animal,
        // an instrument: not a language); v1 played nothing, which made the game unplayable.
        RecordingRandom random = new RecordingRandom();
        Round round = RoundPlanner.plan(GameType.SOUNDS_ALL, 2, 1, Optional.empty(), random);
        assertThat(round.sound()).isPresent();
        assertThat(random.calls).doesNotContain("double");
        assertThat(RoundPlanner.plan(GameType.NUMBERS, 2, 1, Optional.empty(), new RecordingRandom()).sound())
            .as("spoken questions: French, English and Chinese only").isEmpty();
    }

    private static String folder(String picture) {
        return picture.substring(0, picture.lastIndexOf('/'));
    }

    private static String name(String folder) {
        return folder.substring(folder.lastIndexOf('/') + 1);
    }

    private static List<String> names(List<String> folders) {
        return folders.stream().map(RoundPlannerTest::name).toList();
    }

    /** Returns 0 for every draw and records the bounds asked for. */
    private static final class RecordingRandom implements RandomGenerator {
        private final List<String> calls = new ArrayList<>();

        @Override
        public long nextLong() {
            throw new UnsupportedOperationException();
        }

        @Override
        public int nextInt(int bound) {
            calls.add("int " + bound);
            return 0;
        }

        @Override
        public double nextDouble() {
            calls.add("double");
            return 0;
        }
    }
}
