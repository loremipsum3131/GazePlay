package net.gazeplay.games.math101.logic;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.random.RandomGenerator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class QuestionTest {

    @Test
    void everyQuestionHasItsAnswerOnOneCardAndTwoOtherValues() {
        RandomGenerator random = RandomGenerator.of("L64X128MixRandom");
        for (MathGameType type : MathGameType.values()) {
            for (int max : new int[] {3, 5, 8, 12, 20, 30}) {
                for (int i = 0; i < 300; i++) {
                    Question question = Question.draw(type, max, random);
                    assertThat(question.number1()).isBetween(0, max);
                    assertThat(question.number2()).isBetween(0, max);
                    assertThat(question.values()).hasSize(3).doesNotHaveDuplicates();
                    assertThat(new HashSet<>(question.values())).hasSize(3);
                    assertThat(question.values().get(question.winner())).isEqualTo(question.answer());
                    assertThat(question.answer()).isEqualTo(compute(question));
                    assertThat(question.answer()).isNotNegative();
                    if (question.operation() == MathOperation.DIVIDE) {
                        assertThat(question.number2()).isNotZero();
                    }
                }
            }
        }
    }

    @Test
    void singleOperationGamesAskOnlyTheirOperation() {
        RandomGenerator random = RandomGenerator.of("L64X128MixRandom");
        for (int i = 0; i < 50; i++) {
            assertThat(Question.draw(MathGameType.ADDITION, 8, random).operation()).isEqualTo(MathOperation.PLUS);
            assertThat(Question.draw(MathGameType.SUBTRACTION, 8, random).operation()).isEqualTo(MathOperation.MINUS);
            assertThat(Question.draw(MathGameType.MULTIPLICATION, 8, random).operation())
                .isEqualTo(MathOperation.MULTIPLY);
            assertThat(Question.draw(MathGameType.DIVISION, 8, random).operation()).isEqualTo(MathOperation.DIVIDE);
        }
        HashSet<MathOperation> all = new HashSet<>();
        for (int i = 0; i < 200; i++) {
            all.add(Question.draw(MathGameType.ALL, 8, random).operation());
        }
        assertThat(all).hasSize(4);
    }

    @Test
    void theFormulaReadsAsInV1() {
        Question question = new Question(7, 3, MathOperation.MINUS, 4, 1, java.util.List.of(9, 4, 2));
        assertThat(question.formula()).isEqualTo("7 - 3 = ? ");
    }

    @Test
    void v1Layout() {
        MathLayout layout = new MathLayout(1200, 800);
        assertThat(layout.bibouleWidth()).isEqualTo(450);
        assertThat(layout.bibouleX()).isEqualTo(700);
        assertThat(layout.boardWidth(100)).isEqualTo(540);
        assertThat(layout.boardWidth(600)).isEqualTo(650);
        assertThat(layout.boardX(540)).isEqualTo(80);
        assertThat(layout.cardHeight()).isCloseTo(400 / (double) 1.16f, within(1e-9));
        assertThat(layout.cardX(1)).isCloseTo((400 - layout.cardWidth()) / 2 + 400, within(1e-9));
    }

    private static int compute(Question question) {
        return switch (question.operation()) {
            case PLUS -> question.number1() + question.number2();
            case MINUS -> question.number1() - question.number2();
            case MULTIPLY -> question.number1() * question.number2();
            case DIVIDE -> {
                assertThat(question.number1() % question.number2()).isZero();
                yield question.number1() / question.number2();
            }
        };
    }
}
