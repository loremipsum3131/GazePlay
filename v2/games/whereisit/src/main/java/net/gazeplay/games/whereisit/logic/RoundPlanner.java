package net.gazeplay.games.whereisit.logic;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.random.RandomGenerator;

/**
 * Builds the rounds of the WhereIsIt games exactly as v1 {@code WhereIsIt.pickAndBuildRandomPictures}, with the
 * same draws in the same order: the card to find, then for each card its folder (drawn without replacement)
 * and one of its pictures, and for the card to find the voice of the spoken question.
 */
public final class RoundPlanner {

    /** Folder of the cat pictures, the answer of every round of {@link GameType.Kind#DYNAMIC}. */
    static final String DYNAMIC_WINNER = "dynamic/images/cats";

    private RoundPlanner() {
    }

    /**
     * The folders a round of {@code type} draws from, sorted. v1 kept a folder of {@code images/} when its
     * resource path {@code data/<v1 folder>/images/<name>} <em>contains</em> one of the names listed for the
     * variant in {@code variants.json} (all folders when the variant lists none). This rule is kept as is,
     * with its side effects: "pig" also selects "pigeon", "horse" "seahorse", and the letters "I", "L" and "T"
     * of "whereIsTheLetter" make every letter variant show the whole alphabet.
     *
     * @param level level of {@link GameType.Kind#DYNAMIC} (1 to 5), ignored by the other kinds
     */
    public static List<String> folders(GameType type, int level) {
        Map<String, List<String>> pictures = pictures(type);
        List<String> result = new ArrayList<>();
        if (type.kind() == GameType.Kind.DYNAMIC) {
            String prefix = "dynamic/images/lvl" + level + "/";
            for (String folder : pictures.keySet()) {
                if (folder.startsWith(prefix) && folder.indexOf('/', prefix.length()) < 0) {
                    result.add(folder);
                }
            }
        } else {
            List<String> names = Contents.VARIANTS.getOrDefault(type.gameId(), Map.of())
                .getOrDefault(type.legacyVariant(), List.of());
            for (String folder : pictures.keySet()) {
                if (!folder.startsWith("images/") || folder.indexOf('/', "images/".length()) >= 0) {
                    continue;
                }
                String legacyPath = "data/" + type.legacyDirectory() + "/" + folder;
                if (names.isEmpty() || names.stream().anyMatch(legacyPath::contains)) {
                    result.add(folder);
                }
            }
        }
        result.sort(null);
        return result;
    }

    /**
     * Plans a round of {@code cards} cards.
     *
     * @param level         level of {@link GameType.Kind#DYNAMIC} (see {@link LevelAdapter})
     * @param voiceLanguage v1 language code of the spoken questions ({@link #voiceLanguage}), empty: no sound
     */
    public static Round plan(GameType type, int cards, int level, Optional<String> voiceLanguage,
                             RandomGenerator random) {
        int winner = random.nextInt(cards);
        List<String> folders = new ArrayList<>(folders(type, level));
        if (folders.isEmpty()) {
            throw new IllegalStateException("No pictures for " + type + " at level " + level);
        }
        List<String> pictures = new ArrayList<>(cards);
        String question;
        Optional<String> sound = Optional.empty();
        switch (type.kind()) {
            case ODD_ONE_OUT -> {
                String common = folders.remove(random.nextInt(folders.size()));
                String odd = folders.remove(random.nextInt(folders.size()));
                for (int card = 0; card < cards; card++) {
                    pictures.add(pick(type, card == winner ? odd : common, random));
                }
                // v1: the spoken question of this game was disabled ("to avoid freeze").
                question = "question.odd";
            }
            case DYNAMIC -> {
                String common = folders.remove(random.nextInt(folders.size()));
                String name = name(DYNAMIC_WINNER);
                question = "question.dynamic." + name;
                for (int card = 0; card < cards; card++) {
                    pictures.add(pick(type, card == winner ? DYNAMIC_WINNER : common, random));
                    if (card == winner) {
                        sound = sound(type, "dynamic/sounds", name, voiceLanguage, random);
                    }
                }
            }
            default -> {
                question = null;
                for (int card = 0; card < cards; card++) {
                    String folder = folders.remove(random.nextInt(folders.size()));
                    pictures.add(pick(type, folder, random));
                    if (card == winner) {
                        String name = name(folder);
                        sound = sound(type, "sounds", name, voiceLanguage, random);
                        question = type.kind() == GameType.Kind.SOUNDS ? "question.listen" : "question." + name;
                    }
                }
            }
        }
        return new Round(winner, pictures, question, sound);
    }

    /**
     * v1 language code of the spoken questions for {@code locale}: they exist in French, English and Chinese
     * only (v1 played none in the other languages, even in "Where is the sound?").
     */
    public static Optional<String> voiceLanguage(Locale locale) {
        return switch (locale.getLanguage()) {
            case "fr" -> Optional.of("fra");
            case "en" -> Optional.of("eng");
            case "zh" -> Optional.of("chn");
            default -> Optional.empty();
        };
    }

    private static Map<String, List<String>> pictures(GameType type) {
        Map<String, List<String>> pictures = Contents.PICTURES.get(type.gameId());
        if (pictures == null) {
            throw new IllegalStateException("No pictures for game " + type.gameId());
        }
        return pictures;
    }

    private static String pick(GameType type, String folder, RandomGenerator random) {
        List<String> files = pictures(type).get(folder);
        return folder + "/" + files.get(random.nextInt(files.size()));
    }

    /**
     * v1 {@code getPathSound}: the voice (man or woman) is drawn even for the sounds of "Where is the sound?".
     * Those sounds (an animal, an instrument) do not depend on the language: played in every language (v1 played
     * nothing outside French, English and Chinese, which made the game unplayable). The draw is kept so that the
     * random sequence stays the same.
     */
    private static Optional<String> sound(GameType type, String root, String name, Optional<String> language,
                                          RandomGenerator random) {
        if (type.kind() == GameType.Kind.SOUNDS) {
            if (language.isPresent()) {
                random.nextDouble();
            }
            return Optional.of("sounds/" + name + ".mp3");
        }
        if (language.isEmpty()) {
            return Optional.empty();
        }
        String voice = random.nextDouble() > 0.5 ? "m" : "w";
        String code = language.get();
        return Optional.of(root + "/" + code + "/" + name + "." + voice + "." + code + ".mp3");
    }

    private static String name(String folder) {
        return folder.substring(folder.lastIndexOf('/') + 1);
    }
}
