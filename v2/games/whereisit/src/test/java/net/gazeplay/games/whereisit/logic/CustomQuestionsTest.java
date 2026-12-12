package net.gazeplay.games.whereisit.logic;

import org.junit.jupiter.api.Test;

import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

class CustomQuestionsTest {

    /** The questions.csv of the v1 example folder (old-website/exemple-where-is-it.zip), plus English. */
    private static final String EXAMPLE = """
        ,pictos,fra,eng
        baignoire,baignoire_3.png,Où est la baignoire ?,Where is the bathtub?
        bus,autobus_1.png;bus.png,Où est le bus ?,Where is the bus?
        gâteau,gâteau_1.png,Où est le gâteau ?,
        maison,,,
        """;

    @Test
    void readsTheQuestionOfAFolderInTheV1Language() {
        CustomQuestions questions = CustomQuestions.parse(EXAMPLE);

        assertThat(questions.text("bus", "fra")).isEqualTo("Où est le bus ?");
        assertThat(questions.text("bus", "eng")).isEqualTo("Where is the bus?");
        assertThat(questions.text("gâteau", "fra")).isEqualTo("Où est le gâteau ?");
    }

    @Test
    void fallsBackToEnglishThenToTheV1UntranslatedText() {
        CustomQuestions questions = CustomQuestions.parse(EXAMPLE);

        // v1 Multilinguism.getTranslation: a missing or blank text gives the English one...
        assertThat(questions.text("bus", "deu")).isEqualTo("Where is the bus?");
        // ... and a missing English text "[untranslated!] <key>".
        assertThat(questions.text("gâteau", "deu")).isEqualTo("[untranslated!] gâteau");
        assertThat(questions.text("maison", "fra")).isEqualTo("[untranslated!] maison");
        assertThat(questions.text("vélo", "fra")).isEqualTo("[untranslated!] vélo");
        assertThat(CustomQuestions.NONE.text("bus", "fra")).isEqualTo("[untranslated!] bus");
        assertThat(CustomQuestions.parse("").text("bus", "fra")).isEqualTo("[untranslated!] bus");
    }

    @Test
    void readsThePictogramsSeparatedBySemicolons() {
        CustomQuestions questions = CustomQuestions.parse(EXAMPLE);

        assertThat(questions.pictograms("bus")).containsExactly("autobus_1.png", "bus.png");
        assertThat(questions.pictograms("baignoire")).containsExactly("baignoire_3.png");
        // v1 fell back to the English question, a file name that does not exist.
        assertThat(questions.pictograms("maison")).containsExactly("[untranslated!] maison");
        assertThat(CustomQuestions.parse(",pictos\nbus, a.png ; ;b.png\n").pictograms("bus"))
            .containsExactly("a.png", "b.png");
    }

    @Test
    void cellsAreSplitOnCommasWithoutQuotingAndStripped() {
        CustomQuestions questions = CustomQuestions.parse("x,fra\r\n  bus , \"Où, est le bus ?\" , extra\r\n");

        // As v1 I18N: no quoting, the extra cells of a line longer than the header are ignored (v1 failed).
        assertThat(questions.text("bus", "fra")).isEqualTo("\"Où");
    }

    @Test
    void theV1LanguageCodes() {
        assertThat(CustomQuestions.legacyLanguage(Locale.FRENCH)).isEqualTo("fra");
        assertThat(CustomQuestions.legacyLanguage(Locale.ENGLISH)).isEqualTo("eng");
        assertThat(CustomQuestions.legacyLanguage(Locale.of("es"))).isEqualTo("spa");
        assertThat(CustomQuestions.legacyLanguage(Locale.GERMANY)).isEqualTo("deu");
        assertThat(CustomQuestions.legacyLanguage(Locale.CHINESE)).isEqualTo("chn");
        assertThat(CustomQuestions.legacyLanguage(Locale.of("sq"))).isEqualTo("alb");
        assertThat(CustomQuestions.legacyLanguage(Locale.of("vi"))).isEqualTo("vnm");
        assertThat(CustomQuestions.legacyLanguage(Locale.of("ms"))).isEqualTo("zsm");
        assertThat(CustomQuestions.legacyLanguage(Locale.of("sv"))).isEqualTo("sv");
    }
}
