package net.gazeplay.sdk.mascot;

import javafx.geometry.Bounds;
import javafx.geometry.Point2D;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.paint.Color;
import javafx.scene.paint.Paint;
import javafx.scene.shape.Ellipse;
import javafx.scene.shape.Shape;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;

import static org.assertj.core.api.Assertions.assertThat;

/** The acceptance criteria of the kit on the component: colours by role, pupils, independent axes, release. */
@Tag("fx")
class MascotViewTest {

    private final List<MascotView> views = new ArrayList<>();

    private MascotView view() {
        return Fx.call(() -> {
            MascotView view = new MascotView();
            views.add(view);
            return view;
        });
    }

    @AfterEach
    void dispose() {
        Fx.run(() -> views.forEach(MascotView::dispose));
    }

    /** Every emotion with every colour: same shapes, eyes, pupils, mouth and tongue keep their own colours. */
    @ParameterizedTest
    @EnumSource(Emotion.class)
    void everyEmotionWorksWithEveryColourWithoutRecolouringTheFace(Emotion emotion) {
        MascotView view = view();
        List<SvgShape> reference = Fx.call(() -> {
            view.setReducedMotion(true);
            view.setEmotion(emotion);
            return List.copyOf(view.shownShapes().values());
        });
        assertThat(reference).isNotEmpty();
        for (MascotPreset preset : MascotPreset.values()) {
            Fx.run(() -> {
                view.setPalette(preset.palette());
                Map<Shape, SvgShape> shown = view.shownShapes();
                assertThat(List.copyOf(shown.values())).as("shapes of %s in %s", emotion, preset)
                    .isEqualTo(reference);
                Color outline = MascotContrast.outline(preset.color(), MascotPalette.DARK_OUTLINE,
                    MascotPalette.LIGHT_OUTLINE, null);
                shown.forEach((shape, definition) -> {
                    assertThat(shape.getFill()).as("fill of %s in %s %s", definition.id(), emotion, preset)
                        .isEqualTo(expected(definition.fillRole(), definition.fill(), preset, outline));
                    assertThat(shape.getStroke()).as("stroke of %s in %s %s", definition.id(), emotion, preset)
                        .isEqualTo(expected(definition.strokeRole(), definition.stroke(), preset, outline));
                });
            });
        }
    }

    private static Paint expected(PaintRole role, Color fixed, MascotPreset preset, Color outline) {
        if (role == null) {
            return fixed; // hearts of LOVE: their own red
        }
        return switch (role) {
            case BODY -> preset.color();
            case OUTLINE -> outline;
            case EYE_WHITE, HIGHLIGHT -> Color.WHITE;
            case PUPIL, MOUTH -> MascotPalette.DARK_OUTLINE;
            case TONGUE -> Color.web("#F46A79");
        };
    }

    @ParameterizedTest
    @EnumSource(Emotion.class)
    void pupilsStayInTheirEyesAndClosedEyesShowNone(Emotion emotion) {
        MascotView view = view();
        Fx.run(() -> {
            view.setReducedMotion(true);
            view.setHighContrast(true);
            view.setEmotion(emotion);
        });
        EmotionModel model = MascotLibrary.model(emotion);
        long pupils = Fx.call(() -> view.shownShapes().values().stream()
            .filter(shape -> shape.fillRole() == PaintRole.PUPIL).count());
        long open = (long) (model.left().geometry().isPresent() ? 1 : 0) + (model.right().geometry().isPresent() ? 1 : 0);
        assertThat(pupils).as("pupils of %s", emotion).isEqualTo(open);
        if (!model.left().open() && !model.right().open()) {
            assertThat(Fx.call(view::eyesOpen)).isFalse();
        }
        for (double x = -600; x <= 900; x += 75) {
            for (double y = -600; y <= 900; y += 75) {
                Point2D target = new Point2D(x, y);
                Fx.run(() -> {
                    view.lookAtLocal(target);
                    view.settle();
                    assertPupilsInside(view, emotion + " looking at " + target);
                });
            }
        }
        Fx.run(() -> {
            view.lookAtCentre();
            view.settle();
            assertThat(view.pupilOffset(true).orElse(Point2D.ZERO)).isEqualTo(Point2D.ZERO);
            assertThat(view.pupilOffset(false).orElse(Point2D.ZERO)).isEqualTo(Point2D.ZERO);
        });
    }

    /** With the nodes themselves: the pupil ellipse, moved by its group, inside the white minus its outline. */
    private static void assertPupilsInside(MascotView view, String what) {
        Map<Shape, SvgShape> shown = view.shownShapes();
        shown.forEach((shape, definition) -> {
            if (definition.fillRole() != PaintRole.PUPIL) {
                return;
            }
            Ellipse pupil = (Ellipse) shape;
            Parent pupilGroup = pupil.getParent();
            Parent eyeGroup = pupilGroup.getParent();
            Ellipse white = (Ellipse) eyeGroup.getChildrenUnmodifiable().stream()
                .filter(node -> node instanceof Ellipse e && shown.get(e) != null
                    && shown.get(e).fillRole() == PaintRole.EYE_WHITE)
                .findFirst().orElseThrow();
            double innerRx = white.getRadiusX() - white.getStrokeWidth() / 2;
            double innerRy = white.getRadiusY() - white.getStrokeWidth() / 2;
            for (int i = 0; i < 360; i += 5) {
                double a = Math.toRadians(i);
                Point2D p = pupilGroup.localToParent(pupil.getCenterX() + pupil.getRadiusX() * Math.cos(a),
                    pupil.getCenterY() + pupil.getRadiusY() * Math.sin(a));
                double nx = (p.getX() - white.getCenterX()) / innerRx;
                double ny = (p.getY() - white.getCenterY()) / innerRy;
                assertThat(nx * nx + ny * ny).as(what).isLessThanOrEqualTo(1 + 1e-6);
            }
        });
    }

    @Test
    void anEmotionChangedDuringAnAnimationKeepsTheAnimationAndViceVersa() throws Exception {
        MascotView view = view();
        Fx.run(() -> view.play(MascotAnimation.WAVE));
        waitFor("the arm moving", () -> view.rightArmAngle() != 0);
        Fx.run(() -> view.setEmotion(Emotion.SAD));
        Fx.run(() -> view.setPalette(MascotPreset.OCEAN.palette()));
        assertThat(Fx.call(view::getEmotion)).isEqualTo(Emotion.SAD);
        Thread.sleep(80);
        assertThat(Fx.call(() -> view.rightArmAngle() != 0)).as("still waving").isTrue();
        waitFor("the cross-fade done", () -> view.activeAnimationCount() == 1);
        // The face is SAD, the arms are those of SAD's default pose under the running wave.
        assertThat(Fx.call(() -> view.shownShapes().values().stream().anyMatch(s -> "brows-1".equals(s.id()))))
            .isTrue();
        waitFor("the wave over, the arm at rest", () -> view.activeAnimationCount() == 0 && view.atRest());
    }

    @Test
    void anInterruptedAnimationLeavesACoherentPose() throws Exception {
        MascotView view = view();
        AtomicInteger thens = new AtomicInteger();
        Fx.run(() -> view.play(MascotAnimation.CELEBRATE, thens::incrementAndGet));
        waitFor("the hop", () -> view.bodyShiftY() < -2);
        Fx.run(() -> view.play(MascotAnimation.PEEK));
        assertThat(thens.get()).as("then of the interrupted hop").isEqualTo(1);
        Fx.run(() -> {
            view.play(MascotAnimation.WAVE);
            view.play(MascotAnimation.WINK);
            view.play(MascotAnimation.IDLE);
        });
        Thread.sleep(150);
        assertThat(Fx.call(view::atRest)).isFalse();
        Fx.run(view::stopAnimations);
        assertThat(Fx.call(view::atRest)).isTrue();
        assertThat(Fx.call(view::activeAnimationCount)).isZero();

        // Every animation, interrupted at any time by reset: always at rest, neutral.
        for (MascotAnimation animation : MascotAnimation.values()) {
            Fx.run(() -> {
                view.setEmotion(Emotion.LAUGH);
                view.play(animation);
            });
            Thread.sleep(60);
            Fx.run(view::reset);
            assertThat(Fx.call(view::atRest)).as("after %s", animation).isTrue();
            assertThat(Fx.call(view::getEmotion)).isEqualTo(Emotion.NEUTRAL);
            assertThat(Fx.call(view::activeAnimationCount)).isZero();
        }
    }

    @Test
    void everyAnimationEndsAtRest() throws Exception {
        MascotView view = view();
        for (MascotAnimation animation : MascotAnimation.values()) {
            if (animation == MascotAnimation.IDLE) {
                continue; // until stopped
            }
            AtomicInteger thens = new AtomicInteger();
            Fx.run(() -> view.play(animation, thens::incrementAndGet));
            waitFor(animation + " over", () -> view.activeAnimationCount() == 0);
            assertThat(Fx.call(view::atRest)).as("after %s", animation).isTrue();
            assertThat(thens.get()).isEqualTo(1);
        }
    }

    @Test
    void reducedMotionKeepsTheMascotStill() throws Exception {
        MascotView view = view();
        AtomicInteger thens = new AtomicInteger();
        Fx.run(() -> view.play(MascotAnimation.WAVE, thens::incrementAndGet));
        waitFor("the arm moving", () -> view.rightArmAngle() != 0);
        Fx.run(() -> view.setReducedMotion(true));
        assertThat(Fx.call(view::atRest)).isTrue();
        assertThat(thens.get()).isEqualTo(1);
        Fx.run(() -> {
            view.play(MascotAnimation.CELEBRATE, thens::incrementAndGet);
            view.setAutoBlink(true);
            view.setEmotion(Emotion.HAPPY);
        });
        assertThat(thens.get()).as("then at once").isEqualTo(2);
        assertThat(Fx.call(view::atRest)).isTrue();
        // Only the blink timer waits; it never blinks with reduced motion.
        assertThat(Fx.call(view::activeAnimationCount)).isEqualTo(1);
        assertThat(Fx.call(view::getEmotion)).as("at once").isEqualTo(Emotion.HAPPY);
    }

    @Test
    void highContrastThickensTheOutlineAndADarkBodyGetsALightOne() {
        MascotView view = view();
        Fx.run(() -> {
            Shape body = body(view);
            assertThat(body.getStrokeWidth()).isEqualTo(6);
            view.setHighContrast(true);
            assertThat(body.getStrokeWidth()).isEqualTo(6 * MascotView.HIGH_CONTRAST_OUTLINE);
            view.setPalette(MascotPalette.DEFAULT.withBody(Color.web("#1A2050")));
            assertThat(body.getStroke()).isEqualTo(MascotPalette.LIGHT_OUTLINE);
            assertThat(view.outlineProperty().get()).isEqualTo(MascotPalette.LIGHT_OUTLINE);
            Node halo = body.getParent().getParent().getChildrenUnmodifiable().get(0);
            assertThat(halo.isVisible()).isFalse();
            view.setHalo(true);
            assertThat(halo.isVisible()).isTrue();
            assertThat(halo.getEffect()).isNotNull();
            view.setHalo(false);
            assertThat(halo.isVisible()).isFalse();
        });
    }

    private static Shape body(MascotView view) {
        return view.shownShapes().entrySet().stream().filter(e -> "body-1".equals(e.getValue().id()))
            .map(Map.Entry::getKey).findFirst().orElseThrow();
    }

    @Test
    void decorativeByDefaultInteractiveOnDemandWithAFixedGazeArea() throws Exception {
        MascotView view = view();
        Fx.run(() -> {
            Group root = new Group(view);
            new Scene(root, 400, 400);
            assertThat(view.isMouseTransparent()).isTrue();
            assertThat(view.isFocusTraversable()).isFalse();
            assertThat(view.gazeArea().getScene()).isNull();
            view.setSize(300);
            view.setInteractive(true);
            assertThat(view.isMouseTransparent()).isFalse();
            assertThat(view.gazeArea().getScene()).isNotNull();
        });
        Bounds before = Fx.call(() -> view.gazeArea().localToScene(view.gazeArea().getBoundsInLocal()));
        assertThat(before.getWidth()).isEqualTo(300);
        Fx.run(() -> view.play(MascotAnimation.CELEBRATE));
        waitFor("the hop", () -> view.bodyShiftY() < -5);
        Bounds during = Fx.call(() -> view.gazeArea().localToScene(view.gazeArea().getBoundsInLocal()));
        assertThat(during).as("the gaze area never moves").isEqualTo(before);
        Fx.run(() -> view.setInteractive(false));
        assertThat(Fx.call(() -> view.gazeArea().getScene())).isNull();
    }

    @Test
    void disposeReleasesEverythingAndTheViewCanBeCollected() throws Exception {
        AtomicInteger thens = new AtomicInteger();
        List<Shape> kept = new ArrayList<>();
        WeakReference<MascotView> reference = Fx.call(() -> {
            MascotView view = new MascotView();
            Group root = new Group(view);
            new Scene(root, 300, 300);
            view.play(MascotAnimation.IDLE, thens::incrementAndGet);
            view.play(MascotAnimation.WAVE, thens::incrementAndGet);
            view.play(MascotAnimation.CELEBRATE, thens::incrementAndGet);
            view.play(MascotAnimation.BLINK, thens::incrementAndGet);
            view.setAutoBlink(true);
            view.setEmotion(Emotion.LOVE);
            view.lookAtLocal(new Point2D(0, 0));
            assertThat(view.activeAnimationCount()).isGreaterThanOrEqualTo(6);
            kept.addAll(view.shownShapes().keySet());
            view.dispose();
            view.dispose();
            assertThat(view.activeAnimationCount()).isZero();
            assertThat(view.getChildrenUnmodifiable()).isEmpty();
            root.getChildren().clear();
            view.play(MascotAnimation.WAVE);
            view.setEmotion(Emotion.HAPPY);
            assertThat(view.activeAnimationCount()).as("ignored after dispose").isZero();
            return new WeakReference<>(view);
        });
        assertThat(thens.get()).as("no then after dispose").isZero();
        assertThat(kept).allSatisfy(shape -> {
            assertThat(shape.fillProperty().isBound()).isFalse();
            assertThat(shape.strokeProperty().isBound()).isFalse();
        });
        kept.clear();
        for (int i = 0; i < 100 && reference.get() != null; i++) {
            Fx.run(() -> { });
            System.gc();
            Thread.sleep(30);
        }
        assertThat(reference.get()).as("the disposed view is collectable (no timeline or listener keeps it)").isNull();
    }

    @Test
    void preferencesApply() {
        MascotView view = view();
        Fx.run(() -> {
            view.apply(new MascotPreferences(false, "#19BBD0", 150, true, true, true), 200);
            assertThat(view.getSize()).isEqualTo(300);
            assertThat(view.prefWidth(-1)).isEqualTo(300);
            assertThat(view.getPalette().bodyHex()).isEqualTo("#19BBD0");
            assertThat(view.isVisible()).isFalse();
            assertThat(view.isManaged()).isFalse();
            assertThat(view.isReducedMotion()).isTrue();
            assertThat(view.highContrastProperty().get()).isTrue();
            assertThat(view.haloProperty().get()).isTrue();
        });
    }

    private static void waitFor(String what, BooleanSupplier condition) throws InterruptedException {
        long end = System.nanoTime() + 5_000_000_000L;
        while (!Fx.call(condition::getAsBoolean)) {
            assertThat(System.nanoTime()).as("waiting for " + what).isLessThan(end);
            Thread.sleep(15);
        }
    }
}
