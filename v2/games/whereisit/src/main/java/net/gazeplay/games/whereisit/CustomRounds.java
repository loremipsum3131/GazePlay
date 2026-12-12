package net.gazeplay.games.whereisit;

import javafx.scene.image.Image;
import net.gazeplay.games.whereisit.logic.CardGrid;
import net.gazeplay.games.whereisit.logic.CustomQuestions;
import net.gazeplay.games.whereisit.logic.CustomRoundPlanner;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.UserFiles;

import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Rounds of the caregiver's folder (v1 {@code WhereIsIt} with {@code CUSTOMIZED}): {@code images/<thing>/} holds the
 * pictures of each thing to find, {@code questions.csv} the questions and pictograms, {@code sounds/} the spoken
 * questions, {@code pictos/} the pictograms. The folder is read once, when the game starts, through
 * {@link GameContext#variantFiles()} (read only, in the background); the pictures of each round are then read
 * before it is shown.
 */
final class CustomRounds implements RoundSource {

    /** v1 decoded the pictograms at 500 x 500, proportions kept. */
    private static final double PICTOGRAM_SIZE = 500;

    private final GameContext context;
    private final UserFiles files;
    private final String language;
    private CustomRoundPlanner planner;
    /** Sounds read so far, by path: each is read once for the whole game. */
    private final Map<String, Optional<UserFiles.UserSound>> sounds = new HashMap<>();

    CustomRounds(GameContext context) {
        this.context = context;
        this.files = context.variantFiles();
        this.language = CustomQuestions.legacyLanguage(context.settings().locale());
    }

    @Override
    public void prepare(CardGrid grid, int level, Consumer<Optional<Prepared>> ready) {
        if (planner == null) {
            readFolder(() -> prepare(grid, level, ready));
            return;
        }
        if (!planner.canPlay(grid.cards())) {
            ready.accept(Optional.empty());
            return;
        }
        CustomRoundPlanner.Round round = planner.plan(grid.cards(), context.random());
        Image[] pictures = new Image[grid.cards()];
        Image[] pictograms = new Image[round.pictograms().size()];
        // The pictures, the pictograms and the sound, read in the background, then the round.
        int[] waiting = {pictures.length + pictograms.length + 1};
        Holder<Optional<UserFiles.UserSound>> sound = new Holder<>(Optional.empty());
        Runnable done = () -> {
            if (--waiting[0] == 0) {
                ready.accept(Optional.of(new Prepared(round.winner(), Arrays.asList(pictures), round.question(),
                    sound.value.map(found -> found::play),
                    Arrays.stream(pictograms).filter(java.util.Objects::nonNull).toList())));
            }
        };
        for (int index = 0; index < pictures.length; index++) {
            int card = index;
            // Decoded at the size shown: the card, or the whole screen for the card to find (it grows at the end).
            double scale = card == round.winner() ? grid.zoom() : 1;
            request(done, () -> files.image(round.pictures().get(card), grid.cardWidth() * scale,
                grid.cardHeight() * scale, image -> always(done, () -> pictures[card] = image.orElse(null))));
        }
        for (int index = 0; index < pictograms.length; index++) {
            int pictogram = index;
            request(done, () -> files.image(round.pictograms().get(pictogram), PICTOGRAM_SIZE, PICTOGRAM_SIZE,
                image -> always(done, () -> pictograms[pictogram] = image.orElse(null))));
        }
        request(done, () -> sound(round.sound(), found -> always(done, () -> sound.value = found)));
    }

    /**
     * Asks for a file; when the request itself fails (a name the SDK refuses), counts it as answered with nothing, so
     * that the round is never left waiting.
     */
    private static void request(Runnable done, Runnable ask) {
        try {
            ask.run();
        } catch (IllegalArgumentException e) {
            done.run();
        }
    }

    /** Handles an answer, then counts it, even if handling it failed. */
    private static void always(Runnable done, Runnable handle) {
        try {
            handle.run();
        } finally {
            done.run();
        }
    }

    /** A value filled in by a callback (JavaFX thread). */
    private static final class Holder<T> {
        private T value;

        Holder(T value) {
            this.value = value;
        }
    }

    /** The spoken question {@code path}, read once for the game. */
    private void sound(Optional<String> path, Consumer<Optional<UserFiles.UserSound>> then) {
        if (path.isEmpty()) {
            then.accept(Optional.empty());
            return;
        }
        Optional<UserFiles.UserSound> known = sounds.get(path.get());
        if (known != null) {
            then.accept(known);
            return;
        }
        files.sound(path.get(), found -> {
            sounds.put(path.get(), found);
            then.accept(found);
        });
    }

    /**
     * Reads what the rounds are made of: the folders of {@code images/} and their pictures, {@code questions.csv},
     * the names in {@code sounds/} and {@code pictos/}; then {@code then}.
     */
    private void readFolder(Runnable then) {
        files.list(CustomRoundPlanner.IMAGES, names -> {
            Map<String, List<String>> listing = new LinkedHashMap<>();
            int[] waiting = {names.size() + 3};
            Holder<CustomQuestions> questions = new Holder<>(CustomQuestions.NONE);
            Holder<List<String>> sounds = new Holder<>(List.of());
            Holder<List<String>> pictograms = new Holder<>(List.of());
            Runnable done = () -> {
                if (--waiting[0] == 0) {
                    planner = new CustomRoundPlanner(CustomRoundPlanner.categories(listing), questions.value,
                        sounds.value, pictograms.value, language);
                    then.run();
                }
            };
            for (String name : names) {
                // A file of images/ lists nothing: left out, as v1 kept only the folders holding a picture.
                request(done, () -> files.list(CustomRoundPlanner.IMAGES + "/" + name,
                    inside -> always(done, () -> listing.put(name, inside))));
            }
            // v1 read it as UTF-8; Excel saves it in Windows-1252 ("ANSI"), read as such rather than garbled.
            files.readLegacyText(CustomRoundPlanner.QUESTIONS, text -> always(done,
                () -> questions.value = text.map(CustomQuestions::parse).orElse(CustomQuestions.NONE)));
            files.list(CustomRoundPlanner.SOUNDS, found -> always(done, () -> sounds.value = found));
            files.list(CustomRoundPlanner.PICTOGRAMS, found -> always(done, () -> pictograms.value = found));
        });
    }
}
