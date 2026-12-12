package net.gazeplay.sdk.mascot;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The SVG reader: the files of the kit are read, anything outside the subset is refused with a clear error. */
class MascotSvgTest {

    private static final String OPEN = "<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 256 256\">";

    private static MascotSvg parse(String text) {
        return MascotSvg.parse(new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8)), "test.svg");
    }

    private static MascotSvg kit(Emotion emotion) throws Exception {
        try (InputStream input = MascotSvg.class.getResourceAsStream(MascotLibrary.FOLDER + emotion.resourceName())) {
            assertThat(input).as(emotion.resourceName()).isNotNull();
            return MascotSvg.parse(input, emotion.resourceName());
        }
    }

    @ParameterizedTest
    @EnumSource(Emotion.class)
    void everyFileOfTheKitIsReadWithItsSevenLayers(Emotion emotion) throws Exception {
        MascotSvg svg = kit(emotion);
        assertThat(svg.layers().keySet()).containsExactlyElementsOf(EmotionModel.LAYERS);
        assertThat(svg.viewWidth()).isEqualTo(256);
        EmotionModel model = EmotionModel.of(emotion, svg);
        assertThat(model.body()).hasSize(1);
        assertThat(model.feet()).hasSize(2);
        assertThat(model.left().arm()).hasSize(1);
        assertThat(model.right().arm()).hasSize(1);
    }

    @Test
    void bodyAndFeetAreTheSameInEveryEmotion() throws Exception {
        MascotSvg neutral = kit(Emotion.NEUTRAL);
        for (Emotion emotion : Emotion.values()) {
            MascotSvg svg = kit(emotion);
            assertThat(svg.layer("body")).as("body of %s", emotion).isEqualTo(neutral.layer("body"));
            assertThat(svg.layer("feet")).as("feet of %s", emotion).isEqualTo(neutral.layer("feet"));
        }
    }

    @Test
    void rolesAndFixedColoursAreRead() throws Exception {
        EmotionModel happy = EmotionModel.of(Emotion.HAPPY, kit(Emotion.HAPPY));
        assertThat(happy.body().get(0).fillRole()).isEqualTo(PaintRole.BODY);
        assertThat(happy.body().get(0).strokeRole()).isEqualTo(PaintRole.OUTLINE);
        assertThat(happy.left().eye().get(0).fillRole()).isEqualTo(PaintRole.EYE_WHITE);
        assertThat(happy.mouth()).extracting(SvgShape::fillRole).containsExactly(PaintRole.MOUTH, PaintRole.TONGUE);
        assertThat(happy.left().pupils()).extracting(SvgShape::fillRole)
            .containsExactly(PaintRole.PUPIL, PaintRole.HIGHLIGHT);
        // The hearts of LOVE have no role: their own red.
        EmotionModel love = EmotionModel.of(Emotion.LOVE, kit(Emotion.LOVE));
        assertThat(love.left().pupils()).singleElement().satisfies(heart -> {
            assertThat(heart.fillRole()).isNull();
            assertThat(MascotPalette.hex(heart.fill())).isEqualTo("#E83D65");
        });
    }

    @Test
    void closedEyesWinksAndHeartsHaveNoMovablePupil() throws Exception {
        for (Emotion closed : List.of(Emotion.LAUGH, Emotion.PROUD, Emotion.SLEEPING)) {
            EmotionModel model = EmotionModel.of(closed, kit(closed));
            assertThat(model.left().open()).as("%s left", closed).isFalse();
            assertThat(model.right().open()).as("%s right", closed).isFalse();
            assertThat(model.left().pupils()).isEmpty();
            assertThat(model.right().pupils()).isEmpty();
        }
        EmotionModel wink = EmotionModel.of(Emotion.MISCHIEVOUS, kit(Emotion.MISCHIEVOUS));
        assertThat(wink.left().geometry()).isPresent();
        assertThat(wink.right().open()).isFalse();
        assertThat(wink.right().pupils()).isEmpty();
        EmotionModel love = EmotionModel.of(Emotion.LOVE, kit(Emotion.LOVE));
        assertThat(love.left().geometry()).isEmpty();
        assertThat(love.right().geometry()).isEmpty();
    }

    @Test
    void theSupportedSubsetIsAccepted() {
        MascotSvg svg = parse(OPEN + "<!-- a comment --><g id=\"a\">"
            + "<path d=\"M1 2 L3 4 Q5 6 7 8 C9 10 11 12 13 14 Z\" fill=\"#fff\" stroke=\"none\" stroke-width=\"2\""
            + " stroke-linecap=\"square\" stroke-linejoin=\"bevel\" data-fill-role=\"tongue\" id=\"p\"/>"
            + "<ellipse cx=\"1\" cy=\"2\" rx=\"3\" ry=\"4\" fill=\"red\"/><circle cx=\"1\" cy=\"2\" r=\"3\"/>"
            + "</g><g id=\"empty\"/></svg>");
        assertThat(svg.layer("a")).extracting(SvgShape::kind)
            .containsExactly(SvgShape.Kind.PATH, SvgShape.Kind.ELLIPSE, SvgShape.Kind.CIRCLE);
        SvgShape path = svg.layer("a").get(0);
        assertThat(path.fillRole()).isEqualTo(PaintRole.TONGUE);
        assertThat(path.stroke()).isNull();
        assertThat(path.cx()).isEqualTo(7);
        assertThat(svg.layer("empty")).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "<g id=\"a\"><rect width=\"1\" height=\"1\"/></g>",                        // element
        "<g id=\"a\"><text>hi</text></g>",                                         // element
        "<g id=\"a\"><path d=\"M0 0 A1 1 0 0 0 5 5\"/></g>",                         // arc command
        "<g id=\"a\"><path d=\"M0 0 H5\"/></g>",                                    // command
        "<g id=\"a\"><path d=\"m0 0 l5 5\"/></g>",                                  // relative commands
        "<g id=\"a\"><path d=\"M0 0 Q1 1 2\"/></g>",                                // wrong arity
        "<g id=\"a\"><path d=\"L0 0\"/></g>",                                       // no initial M
        "<g id=\"a\"><path d=\"M0 0\" transform=\"scale(2)\"/></g>",                // attribute
        "<g id=\"a\"><path d=\"M0 0\" style=\"fill:red\"/></g>",                    // attribute
        "<g id=\"a\"><path d=\"M0 0\" fill=\"url(#gradient)\"/></g>",               // paint
        "<g id=\"a\"><path d=\"M0 0\" data-fill-role=\"hair\"/></g>",               // role
        "<g id=\"a\"><ellipse cx=\"1\" cy=\"1\" rx=\"-2\" ry=\"2\"/></g>",          // negative radius
        "<g id=\"a\"><ellipse cx=\"x\" cy=\"1\" rx=\"2\" ry=\"2\"/></g>",           // number
        "<g id=\"a\"><g id=\"b\"/></g>",                                            // nested group
        "<g><circle r=\"1\"/></g>",                                                 // group without id
        "<g id=\"a\"/><g id=\"a\"/>",                                               // duplicate id
        "<circle r=\"1\"/>",                                                        // shape outside a group
        "<g id=\"a\">text</g>",                                                     // text
        "<g id=\"a\"><?php echo 1 ?></g>",                                          // processing instruction
    })
    void anythingOutsideTheSubsetIsRefused(String content) {
        assertThatThrownBy(() -> parse(OPEN + content + "</svg>"))
            .isInstanceOf(MascotFormatException.class)
            .hasMessageStartingWith("test.svg");
    }

    @Test
    void theRootMustBeAnSvgWithAViewBox() {
        assertThatThrownBy(() -> parse("<html/>")).isInstanceOf(MascotFormatException.class);
        assertThatThrownBy(() -> parse("<svg xmlns=\"http://www.w3.org/2000/svg\"/>"))
            .isInstanceOf(MascotFormatException.class).hasMessageContaining("viewBox");
        assertThatThrownBy(() -> parse("<svg viewBox=\"0 0 1 1\"/>"))
            .isInstanceOf(MascotFormatException.class).hasMessageContaining("SVG namespace");
        assertThatThrownBy(() -> parse("not xml")).isInstanceOf(MascotFormatException.class)
            .hasMessageContaining("well-formed");
    }

    /** No DTD at all: no external entity (XXE), no entity expansion ("billion laughs"). */
    @Test
    void doctypesAndEntitiesAreRefused() {
        String external = "<?xml version=\"1.0\"?><!DOCTYPE svg [<!ENTITY x SYSTEM \"file:///etc/passwd\">]>"
            + OPEN + "<g id=\"&x;\"/></svg>";
        String laughs = "<?xml version=\"1.0\"?><!DOCTYPE svg [<!ENTITY a \"aaaaaaaaaa\">"
            + "<!ENTITY b \"&a;&a;&a;&a;&a;&a;&a;&a;&a;&a;\"><!ENTITY c \"&b;&b;&b;&b;&b;&b;&b;&b;&b;&b;\">]>"
            + OPEN + "<g id=\"&c;\"/></svg>";
        for (String text : List.of(external, laughs)) {
            assertThatThrownBy(() -> parse(text)).isInstanceOf(MascotFormatException.class)
                .hasMessageContaining("without DTD");
        }
    }

    @Test
    void aFileTooLargeIsRefusedBeforeParsing() {
        byte[] large = new byte[MascotSvg.MAX_BYTES + 10];
        java.util.Arrays.fill(large, (byte) ' ');
        assertThatThrownBy(() -> MascotSvg.parse(new ByteArrayInputStream(large), "large.svg"))
            .isInstanceOf(MascotFormatException.class).hasMessageContaining("larger than");
    }

    @Test
    void anEmotionFileMustHaveTheLayersOfTheKit() {
        MascotSvg missing = parse(OPEN + "<g id=\"body\"/></svg>");
        assertThatThrownBy(() -> EmotionModel.of(Emotion.HAPPY, missing)).isInstanceOf(MascotFormatException.class)
            .hasMessageContaining("layers must be exactly");
        MascotSvg otherBox = MascotSvg.parse(new ByteArrayInputStream(
            "<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 100 100\"/>".getBytes(StandardCharsets.UTF_8)),
            "box.svg");
        assertThatThrownBy(() -> EmotionModel.of(Emotion.HAPPY, otherBox)).isInstanceOf(MascotFormatException.class)
            .hasMessageContaining("0 0 256 256");
    }
}
