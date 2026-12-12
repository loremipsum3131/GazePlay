package net.gazeplay.sdk.mascot;

import javafx.geometry.BoundingBox;
import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import net.gazeplay.sdk.Audio;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;

import static org.assertj.core.api.Assertions.assertThat;

/** {@link MascotView#say}: bubble, one note per syllable, mouth in rhythm, then removed; interruptions; no leak. */
@Tag("fx")
class MascotSayTest {

    private static final String TEXT = "Bonjour Alex !";
    private final List<MascotView> views = new ArrayList<>();

    /** Records the notes instead of playing them: never the real synthesizer in tests. */
    private static final class RecordingAudio implements Audio {
        final List<int[]> notes = new CopyOnWriteArrayList<>();

        @Override
        public void play(String path) {
            // Not used.
        }

        @Override
        public void note(int program, int key) {
            notes.add(new int[] {program, key});
        }

        @Override
        public void pauseBackgroundMusic() {
            // Not used.
        }
    }

    @AfterEach
    void dispose() {
        Fx.run(() -> views.forEach(MascotView::dispose));
    }

    /** A mascot of the default size in a 1200 x 900 pane, at ({@code x}, {@code y}). */
    private MascotView inPane(double x, double y) {
        return Fx.call(() -> {
            MascotView view = new MascotView();
            view.relocate(x, y);
            Pane pane = new Pane(view);
            pane.resize(1200, 900);
            new Scene(pane, 1200, 900);
            views.add(view);
            return view;
        });
    }

    private static Label text(MascotView view) {
        return (Label) view.speechBubble().lookup(".mascot-bubble-text");
    }

    @Test
    void saysWithABubbleOneNotePerSyllableAndTheMouthInRhythmThenRemovesTheBubble() throws Exception {
        MascotView view = inPane(400, 400);
        RecordingAudio audio = new RecordingAudio();
        AtomicInteger thens = new AtomicInteger();
        AtomicBoolean mouthOpened = new AtomicBoolean();
        Fx.run(() -> {
            view.setEmotion(Emotion.HAPPY);
            view.settle();
            view.say(TEXT, audio, thens::incrementAndGet);
            assertThat(view.isSpeaking()).isTrue();
            assertThat(text(view).getText()).isEqualTo(TEXT);
            assertThat(view.speechBubble().isMouseTransparent()).isTrue();
        });
        long end = System.nanoTime() + 1_000_000_000L;
        while (System.nanoTime() < end) {
            if (Fx.call(view::mouthOpen)) {
                mouthOpened.set(true);
            }
            Thread.sleep(10);
        }
        assertThat(mouthOpened).as("the mouth opens in rhythm").isTrue();
        assertThat(audio.notes).extracting(note -> note[0]).containsOnly(MascotSpeech.PROGRAM);
        assertThat(audio.notes).extracting(note -> note[1]).containsExactly(74, 76, 79, 76, 74);
        assertThat(Fx.call(view::isSpeaking)).as("still to be read").isTrue();
        assertThat(Fx.call(view::getEmotion)).isEqualTo(Emotion.HAPPY);
        waitFor("the bubble removed", () -> !view.isSpeaking());
        assertThat(thens.get()).isEqualTo(1);
        assertThat(Fx.call(view::mouthOpen)).isFalse();
        assertThat(Fx.call(view::activeAnimationCount)).isZero();
    }

    @Test
    void theBubbleIsReadableAndNeverOverTheFace() {
        MascotView above = inPane(400, 400);
        MascotView beside = inPane(100, 0);
        Fx.run(() -> {
            above.say(TEXT, null, null);
            Label label = text(above);
            assertThat(label.getFont().getSize()).as("at the default size").isGreaterThanOrEqualTo(24);
            assertThat(MascotContrast.ratio(Color.web(MascotView.BUBBLE_TEXT), Color.web(MascotView.BUBBLE_FILL)))
                .isGreaterThanOrEqualTo(MascotContrast.TEXT_AA);
            Bounds bubble = bubbleBox(above);
            assertThat(bubble.getMaxY()).as("room above: above the mascot").isLessThan(0);

            beside.say(TEXT, null, null);
            Bounds side = bubbleBox(beside);
            assertThat(side.getMinX()).as("no room above: beside it").isGreaterThan(beside.getSize());
            for (MascotView view : List.of(above, beside)) {
                double k = view.getSize() / 256;
                Bounds eyes = new BoundingBox(71 * k, 85 * k, 114 * k, 68 * k);
                assertThat(bubbleBox(view).intersects(eyes)).as("never over the eyes").isFalse();
            }
        });
    }

    private static Bounds bubbleBox(MascotView view) {
        Node bubble = view.speechBubble().lookup(".mascot-bubble");
        return bubble.getBoundsInParent();
    }

    @Test
    void interruptionsLeaveACoherentState() throws Exception {
        MascotView view = inPane(400, 400);
        AtomicInteger thens = new AtomicInteger();
        Fx.run(() -> view.say(TEXT, null, thens::incrementAndGet));
        waitFor("the mouth open", view::mouthOpen);
        Fx.run(() -> view.setEmotion(Emotion.SAD));
        assertThat(Fx.call(view::isSpeaking)).isFalse();
        assertThat(Fx.call(view::mouthOpen)).isFalse();
        assertThat(thens.get()).as("then of the interrupted speech").isEqualTo(1);

        Fx.run(() -> {
            view.say("Hello!", null, thens::incrementAndGet);
            view.say(TEXT, null, thens::incrementAndGet);
        });
        assertThat(thens.get()).as("another say ends the first").isEqualTo(2);
        Fx.run(view::stopSpeaking);
        assertThat(thens.get()).isEqualTo(3);
        waitFor("the cross-fade of SAD over, nothing left running", () -> view.activeAnimationCount() == 0);

        Fx.run(() -> {
            view.say(TEXT, null, thens::incrementAndGet);
            view.dispose();
            assertThat(view.isSpeaking()).isFalse();
            assertThat(view.activeAnimationCount()).isZero();
            view.say(TEXT, null, thens::incrementAndGet);
            assertThat(view.isSpeaking()).as("ignored after dispose").isFalse();
        });
        Thread.sleep(300);
        assertThat(thens.get()).as("never after dispose").isEqualTo(3);
    }

    @Test
    void reducedMotionKeepsTheMouthStillButPlaysTheNotesAndNoAudioPlaysNothing() throws Exception {
        MascotView view = inPane(400, 400);
        RecordingAudio audio = new RecordingAudio();
        Fx.run(() -> {
            view.setReducedMotion(true);
            view.say(TEXT, audio, null);
        });
        long end = System.nanoTime() + 900_000_000L;
        while (System.nanoTime() < end) {
            assertThat(Fx.call(view::mouthOpen)).isFalse();
            Thread.sleep(10);
        }
        assertThat(audio.notes).hasSize(5);
        assertThat(Fx.call(view::isSpeaking)).isTrue();

        MascotView silent = inPane(400, 400);
        Fx.run(() -> silent.say(TEXT, null, null));
        Thread.sleep(400);
        assertThat(Fx.call(silent::isSpeaking)).as("volume 0: the bubble only").isTrue();
    }

    private static void waitFor(String what, BooleanSupplier condition) throws InterruptedException {
        long end = System.nanoTime() + 6_000_000_000L;
        while (!Fx.call(condition::getAsBoolean)) {
            assertThat(System.nanoTime()).as("waiting for " + what).isLessThan(end);
            Thread.sleep(10);
        }
    }
}
