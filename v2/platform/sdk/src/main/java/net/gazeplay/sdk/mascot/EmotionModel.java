package net.gazeplay.sdk.mascot;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * The shapes of one emotion, sorted for the rig of {@link MascotView}: body and feet (shared by every emotion), and
 * for each side its arm, its eye, its pupils; then brows and mouth. Immutable, loaded once ({@link MascotLibrary}).
 */
record EmotionModel(Emotion emotion, List<SvgShape> feet, List<SvgShape> body, Side left, Side right,
                    List<SvgShape> brows, List<SvgShape> mouth) {

    /** Size of the view box of every mascot file. */
    static final double VIEW_SIZE = 256;
    /** The layers of an emotion file, in drawing order (kit contract). */
    static final List<String> LAYERS = List.of("feet", "arms", "body", "eyes", "pupils", "brows", "mouth");

    /**
     * One side of the face (the side of the viewer).
     *
     * @param geometry the open eye and its pupil, when the pupil can follow a target (absent for closed eyes, the
     *                 arc of a wink, the hearts of LOVE)
     */
    record Side(List<SvgShape> arm, List<SvgShape> eye, List<SvgShape> pupils, Optional<EyeGeometry> geometry) {
        Side {
            arm = List.copyOf(arm);
            eye = List.copyOf(eye);
            pupils = List.copyOf(pupils);
        }

        /** Whether this eye is open (a white with a pupil): closed eyes never show a pupil. */
        boolean open() {
            return eye.stream().anyMatch(shape -> shape.isEllipseWithFill(PaintRole.EYE_WHITE));
        }
    }

    EmotionModel {
        feet = List.copyOf(feet);
        body = List.copyOf(body);
        brows = List.copyOf(brows);
        mouth = List.copyOf(mouth);
    }

    /** Sorts the layers of {@code svg}, the file of {@code emotion}. */
    static EmotionModel of(Emotion emotion, MascotSvg svg) {
        if (svg.viewX() != 0 || svg.viewY() != 0 || svg.viewWidth() != VIEW_SIZE || svg.viewHeight() != VIEW_SIZE) {
            throw new MascotFormatException(svg.name() + ": the view box must be 0 0 256 256");
        }
        if (!svg.layers().keySet().equals(Set.copyOf(LAYERS))) {
            throw new MascotFormatException(svg.name() + ": layers must be exactly " + LAYERS + ", found "
                + svg.layers().keySet());
        }
        double middle = VIEW_SIZE / 2;
        List<SvgShape> arms = svg.layer("arms");
        List<SvgShape> eyes = svg.layer("eyes");
        List<SvgShape> pupils = svg.layer("pupils");
        Side left = side(arms, eyes, pupils, true, middle);
        Side right = side(arms, eyes, pupils, false, middle);
        return new EmotionModel(emotion, svg.layer("feet"), svg.layer("body"), left, right, svg.layer("brows"),
            svg.layer("mouth"));
    }

    private static Side side(List<SvgShape> arms, List<SvgShape> eyes, List<SvgShape> pupils, boolean left,
                             double middle) {
        List<SvgShape> arm = onSide(arms, left, middle);
        List<SvgShape> eye = onSide(eyes, left, middle);
        List<SvgShape> pupil = onSide(pupils, left, middle);
        return new Side(arm, eye, pupil, geometry(eye, pupil));
    }

    private static List<SvgShape> onSide(List<SvgShape> shapes, boolean left, double middle) {
        List<SvgShape> result = new ArrayList<>();
        for (SvgShape shape : shapes) {
            if ((shape.cx() < middle) == left) {
                result.add(shape);
            }
        }
        return result;
    }

    /** The geometry of an open eye whose pupil is an ellipse painted {@link PaintRole#PUPIL}, else empty. */
    private static Optional<EyeGeometry> geometry(List<SvgShape> eye, List<SvgShape> pupils) {
        Optional<SvgShape> white = eye.stream().filter(shape -> shape.kind() == SvgShape.Kind.ELLIPSE
            && shape.fillRole() == PaintRole.EYE_WHITE).findFirst();
        Optional<SvgShape> pupil = pupils.stream().filter(shape -> shape.kind() == SvgShape.Kind.ELLIPSE
            && shape.fillRole() == PaintRole.PUPIL).findFirst();
        if (white.isEmpty() || pupil.isEmpty()
            || pupils.stream().anyMatch(shape -> shape.fillRole() != PaintRole.PUPIL
                && shape.fillRole() != PaintRole.HIGHLIGHT)) {
            return Optional.empty();
        }
        List<double[]> highlights = pupils.stream().filter(shape -> shape.fillRole() == PaintRole.HIGHLIGHT)
            .map(shape -> new double[] {shape.cx(), shape.cy(), Math.max(shape.rx(), shape.ry())}).toList();
        SvgShape w = white.get();
        SvgShape p = pupil.get();
        return Optional.of(new EyeGeometry(w.cx(), w.cy(), w.rx(), w.ry(), w.stroke() == null ? 0 : w.strokeWidth(),
            p.cx(), p.cy(), p.rx(), p.ry(), highlights));
    }
}
