package net.gazeplay.games.whereisit.logic;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.random.RandomGenerator;

/**
 * Rounds of the caregiver's folder (v1 {@code WhereIsIt.pickAndBuildRandomPictures} with {@code CUSTOMIZED}), with
 * the v1 draws in the v1 order: the card to find, then for each card a folder of {@code images/} (without
 * replacement) and one of its pictures. The folder of the card to find names the question (in
 * {@code questions.csv}), its sound (the first file of {@code sounds/} whose name contains the folder's name) and its
 * pictograms (in {@code pictos/}).
 */
public final class CustomRoundPlanner {

    /** Folder of the pictures, one sub-folder per thing to find. */
    public static final String IMAGES = "images";
    /** Folder of the spoken questions. */
    public static final String SOUNDS = "sounds";
    /** Folder of the pictograms. */
    public static final String PICTOGRAMS = "pictos";
    /** File of the questions. */
    public static final String QUESTIONS = "questions.csv";
    /** v1 {@code NBMAXPICTO}: more pictograms than this, and none is shown. */
    public static final int MAX_PICTOGRAMS = 10;

    /** Picture extensions JavaFX decodes (the SDK reads no other). */
    private static final List<String> IMAGE_EXTENSIONS = List.of("png", "jpg", "jpeg", "gif", "bmp");
    /** Sound extensions JavaFX plays (the SDK reads no other). */
    private static final List<String> SOUND_EXTENSIONS = List.of("wav", "mp3", "m4a");

    /**
     * A folder of {@code images/} and its pictures.
     *
     * @param name     name of the folder (the key of {@code questions.csv})
     * @param pictures names of its pictures, sorted
     */
    public record Category(String name, List<String> pictures) {

        public Category {
            Objects.requireNonNull(name, "name");
            pictures = List.copyOf(pictures);
            if (pictures.isEmpty()) {
                throw new IllegalArgumentException("A category needs pictures: " + name);
            }
        }
    }

    /**
     * One round.
     *
     * @param winner     index of the card to find
     * @param pictures   path of each card's picture, relative to the caregiver's folder
     * @param question   the question, in the player's language
     * @param sound      path of the spoken question, if any
     * @param pictograms paths of the pictograms shown under the question (at most {@link #MAX_PICTOGRAMS})
     */
    public record Round(int winner, List<String> pictures, String question, Optional<String> sound,
                        List<String> pictograms) {

        public Round {
            pictures = List.copyOf(pictures);
            pictograms = List.copyOf(pictograms);
            Objects.requireNonNull(question, "question");
            Objects.requireNonNull(sound, "sound");
            if (winner < 0 || winner >= pictures.size()) {
                throw new IllegalArgumentException("Winner " + winner + " out of " + pictures.size() + " cards");
            }
        }
    }

    private final List<Category> categories;
    private final CustomQuestions questions;
    private final List<String> sounds;
    private final List<String> pictograms;
    private final String language;

    /**
     * @param categories the folders of {@code images/} holding at least one picture, sorted
     * @param questions  {@code questions.csv}
     * @param sounds     the names in {@code sounds/}, sorted
     * @param pictograms the names in {@code pictos/}
     * @param language   v1 language code of the player ({@link CustomQuestions#legacyLanguage})
     */
    public CustomRoundPlanner(List<Category> categories, CustomQuestions questions, List<String> sounds,
                              List<String> pictograms, String language) {
        this.categories = List.copyOf(categories);
        this.questions = Objects.requireNonNull(questions, "questions");
        this.sounds = List.copyOf(sounds);
        this.pictograms = List.copyOf(pictograms);
        this.language = Objects.requireNonNull(language, "language");
    }

    /**
     * The folders and their pictures from the listing of {@code images/}: the folders holding at least one picture
     * (v1 {@code WhereIsItVaildator}), sorted by name; a file of {@code images/} lists nothing and is left out.
     *
     * @param listing the names of each entry of {@code images/} and the names it holds
     */
    public static List<Category> categories(java.util.Map<String, List<String>> listing) {
        List<Category> result = new ArrayList<>();
        listing.entrySet().stream().sorted(java.util.Map.Entry.comparingByKey()).forEach(entry -> {
            List<String> pictures = entry.getValue().stream().filter(name -> hasExtension(name, IMAGE_EXTENSIONS))
                .sorted().toList();
            if (!pictures.isEmpty()) {
                result.add(new Category(entry.getKey(), pictures));
            }
        });
        return result;
    }

    /** Whether a round of {@code cards} cards can be played: one folder per card (v1 failed otherwise). */
    public boolean canPlay(int cards) {
        return cards > 0 && categories.size() >= cards;
    }

    /**
     * Plans a round of {@code cards} cards.
     *
     * @throws IllegalStateException when there are fewer folders than cards ({@link #canPlay})
     */
    public Round plan(int cards, RandomGenerator random) {
        if (!canPlay(cards)) {
            throw new IllegalStateException(categories.size() + " folders for " + cards + " cards");
        }
        int winner = random.nextInt(cards);
        List<Category> left = new ArrayList<>(categories);
        List<String> pictures = new ArrayList<>(cards);
        Category found = null;
        for (int card = 0; card < cards; card++) {
            Category category = left.remove(random.nextInt(left.size()));
            String picture = category.pictures().get(random.nextInt(category.pictures().size()));
            pictures.add(IMAGES + "/" + category.name() + "/" + picture);
            if (card == winner) {
                found = category;
            }
        }
        String name = Objects.requireNonNull(found).name();
        return new Round(winner, pictures, questions.text(name, language), sound(name), pictograms(name));
    }

    /** v1 {@code getPathSound}: the first sound whose name contains the folder's name. */
    private Optional<String> sound(String folder) {
        return sounds.stream().filter(name -> name.contains(folder) && hasExtension(name, SOUND_EXTENSIONS))
            .findFirst().map(name -> SOUNDS + "/" + name);
    }

    /** v1 {@code getPictograms}: those that exist; none when there are more than {@link #MAX_PICTOGRAMS}. */
    private List<String> pictograms(String folder) {
        List<String> found = questions.pictograms(folder).stream().filter(pictograms::contains)
            .filter(name -> hasExtension(name, IMAGE_EXTENSIONS)).map(name -> PICTOGRAMS + "/" + name).toList();
        return found.size() > MAX_PICTOGRAMS ? List.of() : found;
    }

    private static boolean hasExtension(String name, List<String> extensions) {
        String lower = name.toLowerCase(Locale.ROOT);
        return extensions.stream().anyMatch(extension -> lower.endsWith("." + extension));
    }
}
