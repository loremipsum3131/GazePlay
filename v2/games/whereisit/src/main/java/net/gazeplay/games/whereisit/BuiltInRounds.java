package net.gazeplay.games.whereisit;

import javafx.scene.image.Image;
import net.gazeplay.games.whereisit.logic.CardGrid;
import net.gazeplay.games.whereisit.logic.GameType;
import net.gazeplay.games.whereisit.logic.Round;
import net.gazeplay.games.whereisit.logic.RoundPlanner;
import net.gazeplay.sdk.GameContext;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

/** Rounds of the game's own pictures and sounds ({@link RoundPlanner}), prepared at once. */
final class BuiltInRounds implements RoundSource {

    private final GameContext context;
    private final GameType type;
    private final Optional<String> voiceLanguage;

    BuiltInRounds(GameContext context, GameType type) {
        this.context = context;
        this.type = type;
        this.voiceLanguage = RoundPlanner.voiceLanguage(context.settings().locale());
    }

    @Override
    public void prepare(CardGrid grid, int level, Consumer<Optional<Prepared>> ready) {
        Round round = RoundPlanner.plan(type, grid.cards(), level, voiceLanguage, context.random());
        List<Image> pictures = new ArrayList<>(grid.cards());
        for (int index = 0; index < grid.cards(); index++) {
            // Decoded at the size shown: the card, or the whole screen for the card to find (it grows at the end).
            double scale = index == round.winner() ? grid.zoom() : 1;
            pictures.add(context.assets().image(round.pictures().get(index), grid.cardWidth() * scale,
                grid.cardHeight() * scale));
        }
        Optional<Runnable> sound = round.sound().map(path -> () -> context.audio().play(path));
        ready.accept(Optional.of(new Prepared(round.winner(), pictures,
            context.translations().text(round.questionKey()), sound, List.of())));
    }
}
