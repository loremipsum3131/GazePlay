package net.gazeplay.app;

import net.gazeplay.core.catalog.GameCatalog;
import net.gazeplay.sdk.GameDescriptor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Locale;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@code --game <v1 name>}: GazePlay 1.x command lines and shortcuts keep starting the same game, now always a
 * v2 game (the GazePlay 1.x bridge, ADR-0010, is retired). The names are those of the 1.x menu, frozen here when
 * the bridge was removed, plus the two evaluation games and the customized WhereIsIt ({@code WhereIsIt}).
 */
class GameByV1NameTest {

    private static final GameCatalog CATALOG = GameCatalog.discover(GameByV1NameTest.class.getClassLoader());

    @ParameterizedTest
    @ValueSource(strings = {"BibJump", "Blocks", "Bottle", "Cakes", "CasseBrique", "colorblend", "ColoredBubbles",
        "Coloring", "Connect4", "Creampie", "CupsBalls", "Dice", "Divisor", "DotToDot", "EggGame", "FindTheOddOneOut",
        "FlowerOfNumbers", "Follow", "FrogsRace", "GazePlayEval", "GazePlayEvalTest", "GazeRace", "GooseGame",
        "Horses", "Horses Simplified", "Labyrinth", "Ladder", "Letters", "MagicCards", "Math101: Addition",
        "Math101: All operations", "Math101: Division", "Math101: Multiplication", "Math101: Substraction",
        "Memory", "MemoryLetters", "MemoryNumbers", "Ninja", "OpenMemory", "OpenMemoryLetters", "OpenMemoryNumbers",
        "Opinions", "Order", "PersonalizeEggGame", "Pet", "Piano", "PortraitBubbles", "Potions", "Puzzle",
        "Rabbits", "RockPaperScissors", "Room", "RushHour", "ScratchCard", "Scribble", "ShootTheBiboules",
        "ShootTheRobots", "Simon", "SoundsOfLife", "SpaceGame", "SpotDifference", "SprintFinish",
        "SprintFinishMouse", "SurviveAgainstRobots", "SurviveAgainstRobotsMouse", "TicTacToe", "TowerDefense",
        "TrainSwitches", "WhacAMole", "WhereIsTheAnimal", "WhereIsTheColor", "WhereIsTheFlag", "WhereIsTheLetter",
        "WhereIsTheNumber", "WhereIsTheShape", "WhereIsTheSound", "WhereIsIt"})
    void everyV1GameNameStartsAV2Game(String v1Name) {
        Optional<GameDescriptor> game = CATALOG.find(v1Name);

        assertThat(game).as(v1Name).isPresent();
        assertThat(game.orElseThrow().legacyName()).isEqualToIgnoringCase(v1Name);
        // As in v1, the case of the name does not matter.
        assertThat(CATALOG.find(v1Name.toUpperCase(Locale.ROOT))).isEqualTo(game);
    }

    @Test
    void aV2IdStillWorksAndAnUnknownNameFindsNothing() {
        assertThat(CATALOG.find("bubbles")).map(GameDescriptor::legacyName).contains("ColoredBubbles");
        assertThat(CATALOG.find("WhereIsIt")).map(GameDescriptor::id).contains("whereisit-custom");
        assertThat(CATALOG.find("NoSuchGame")).isEmpty();
    }
}
