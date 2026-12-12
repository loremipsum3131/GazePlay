package net.gazeplay.games.whereisit.logic;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.random.RandomGenerator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CustomRoundPlannerTest {

    private static final CustomQuestions QUESTIONS = CustomQuestions.parse("""
        ,pictos,fra,eng
        bus,bus.png;autobus.png,Où est le bus ?,Where is the bus?
        car,car.png,Où est la voiture ?,Where is the car?
        house,,Où est la maison ?,Where is the house?
        """);

    private static final List<CustomRoundPlanner.Category> CATEGORIES = CustomRoundPlanner.categories(Map.of(
        "house", List.of("b.jpg", "a.PNG"),
        "car", List.of("car.jpeg"),
        "bus", List.of("bus.gif", "notes.txt"),
        "empty", List.of("readme.txt"),
        "readme.txt", List.of()));

    @Test
    void keepsTheFoldersHoldingAPictureSortedWithTheirPicturesSorted() {
        assertThat(CATEGORIES).containsExactly(
            new CustomRoundPlanner.Category("bus", List.of("bus.gif")),
            new CustomRoundPlanner.Category("car", List.of("car.jpeg")),
            new CustomRoundPlanner.Category("house", List.of("a.PNG", "b.jpg")));
    }

    @Test
    void drawsAsV1TheCardToFindThenAFolderAndAPicturePerCard() {
        CustomRoundPlanner planner = new CustomRoundPlanner(CATEGORIES, QUESTIONS, List.of(), List.of(), "fra");
        RandomGenerator random = new SplittableRandom(3);
        RandomGenerator replay = new SplittableRandom(3);

        CustomRoundPlanner.Round round = planner.plan(3, random);

        // The same draws, in the v1 order.
        int winner = replay.nextInt(3);
        List<CustomRoundPlanner.Category> left = new java.util.ArrayList<>(CATEGORIES);
        for (int card = 0; card < 3; card++) {
            CustomRoundPlanner.Category category = left.remove(replay.nextInt(left.size()));
            String picture = category.pictures().get(replay.nextInt(category.pictures().size()));
            assertThat(round.pictures().get(card)).isEqualTo("images/" + category.name() + "/" + picture);
        }
        assertThat(round.winner()).isEqualTo(winner);
        assertThat(random.nextLong()).isEqualTo(replay.nextLong());
    }

    @Test
    void theFolderToFindNamesTheQuestionTheSoundAndThePictograms() {
        List<String> sounds = List.of("bus-notes.txt", "car.mp3", "le bus.WAV", "minibus.mp3");
        List<String> pictograms = List.of("autobus.png", "bus.png", "car.png");
        CustomRoundPlanner planner = new CustomRoundPlanner(CATEGORIES, QUESTIONS, sounds, pictograms, "fra");
        Set<String> seen = new HashSet<>();
        RandomGenerator random = new SplittableRandom(1);
        for (int round = 0; round < 60; round++) {
            CustomRoundPlanner.Round planned = planner.plan(2, random);
            String found = planned.pictures().get(planned.winner()).split("/", -1)[1];
            seen.add(found);
            switch (found) {
                case "bus" -> {
                    assertThat(planned.question()).isEqualTo("Où est le bus ?");
                    // v1: the first sound whose name contains the folder's name (a sound file).
                    assertThat(planned.sound()).contains("sounds/le bus.WAV");
                    assertThat(planned.pictograms()).containsExactly("pictos/bus.png", "pictos/autobus.png");
                }
                case "car" -> {
                    assertThat(planned.question()).isEqualTo("Où est la voiture ?");
                    assertThat(planned.sound()).contains("sounds/car.mp3");
                    assertThat(planned.pictograms()).containsExactly("pictos/car.png");
                }
                default -> {
                    assertThat(planned.question()).isEqualTo("Où est la maison ?");
                    assertThat(planned.sound()).isEqualTo(Optional.empty());
                    // v1: the English question as file name: no such pictogram.
                    assertThat(planned.pictograms()).isEmpty();
                }
            }
            assertThat(planned.pictures()).hasSize(2).doesNotHaveDuplicates();
        }
        assertThat(seen).containsExactlyInAnyOrder("bus", "car", "house");
    }

    @Test
    void moreThanTenPictogramsShowNone() {
        StringBuilder names = new StringBuilder();
        List<String> files = new java.util.ArrayList<>();
        for (int i = 0; i < 11; i++) {
            names.append(i == 0 ? "" : ";").append(i).append(".png");
            files.add(i + ".png");
        }
        CustomQuestions questions = CustomQuestions.parse(",pictos\nbus," + names + "\n");
        List<CustomRoundPlanner.Category> one = List.of(new CustomRoundPlanner.Category("bus", List.of("b.png")));

        assertThat(new CustomRoundPlanner(one, questions, List.of(), files, "fra").plan(1, new SplittableRandom(0))
            .pictograms()).isEmpty();
        assertThat(new CustomRoundPlanner(one, questions, List.of(), files.subList(0, 10), "fra")
            .plan(1, new SplittableRandom(0)).pictograms()).hasSize(10);
    }

    @Test
    void fewerFoldersThanCardsCannotBePlayed() {
        CustomRoundPlanner planner = new CustomRoundPlanner(CATEGORIES, QUESTIONS, List.of(), List.of(), "fra");

        assertThat(planner.canPlay(3)).isTrue();
        assertThat(planner.canPlay(4)).isFalse();
        assertThat(new CustomRoundPlanner(List.of(), QUESTIONS, List.of(), List.of(), "fra").canPlay(1)).isFalse();
        assertThatThrownBy(() -> planner.plan(4, new SplittableRandom(0))).isInstanceOf(IllegalStateException.class);
    }
}
