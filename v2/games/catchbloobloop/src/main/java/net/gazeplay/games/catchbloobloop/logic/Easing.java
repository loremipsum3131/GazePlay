package net.gazeplay.games.catchbloobloop.logic;

/**
 * Cartoon easing curves (Robert Penner's family): {@code t} from 0 to 1 gives the fraction of the way done, 0 at the
 * start and 1 at the end. Some overshoot (back, elastic) on purpose: anticipation, overshoot and bounces make the
 * motion read as alive. {@link #smooth} is the reduced-motion curve: no overshoot, no bounce.
 */
public final class Easing {

    /** Back curves: about 10 % of overshoot. */
    static final double BACK = 1.70158;

    private Easing() {
    }

    /** Cubic ease-out: fast start, gentle arrival. */
    public static double easeOutCubic(double t) {
        double u = 1 - t;
        return 1 - u * u * u;
    }

    /** Quintic ease-out: very fast start, very gentle arrival. */
    public static double easeOutQuint(double t) {
        double u = 1 - t;
        return 1 - u * u * u * u * u;
    }

    /** Cubic ease-in-out. */
    public static double easeInOutCubic(double t) {
        return t < 0.5 ? 4 * t * t * t : 1 - Math.pow(-2 * t + 2, 3) / 2;
    }

    /** Back-in: first a little backwards (anticipation, down to about -10 %), then away. */
    public static double backIn(double t) {
        return (BACK + 1) * t * t * t - BACK * t * t;
    }

    /** Back-out: arrives past the end (about +10 %), then settles. */
    public static double backOut(double t) {
        double u = t - 1;
        return 1 + (BACK + 1) * u * u * u + BACK * u * u;
    }

    /** Elastic-out: shoots past the end and settles in two or three damped bounces ("boing"). */
    public static double elasticOut(double t) {
        if (t <= 0) {
            return 0;
        }
        if (t >= 1) {
            return 1;
        }
        return Math.pow(2, -9 * t) * Math.sin((t * 8 - 0.75) * (2 * Math.PI / 3)) + 1;
    }

    /** Bounce-out: falls and bounces three times on the end, never past it. */
    public static double bounceOut(double t) {
        double n = 7.5625;
        double d = 2.75;
        if (t < 1 / d) {
            return n * t * t;
        }
        if (t < 2 / d) {
            double u = t - 1.5 / d;
            return n * u * u + 0.75;
        }
        if (t < 2.5 / d) {
            double u = t - 2.25 / d;
            return n * u * u + 0.9375;
        }
        double u = t - 2.625 / d;
        return n * u * u + 0.984375;
    }

    /** Smoothstep: the reduced-motion curve, monotonic, no overshoot. */
    public static double smooth(double t) {
        double c = Math.clamp(t, 0, 1);
        return c * c * (3 - 2 * c);
    }

    /**
     * Damped oscillation, from -1 to 1: {@code sin(2 pi f t) * envelope}. The envelope rises quickly (first
     * {@code 10 %}) and decays as {@code e^(-decay t)}, so a shake or a wriggle starts and ends at rest, never in
     * regular steps.
     *
     * @param t         time in seconds since the start
     * @param frequency oscillations per second
     * @param decay     decay rate per second (0: no decay)
     * @param duration  total duration in seconds (the envelope is 0 at both ends)
     */
    public static double damped(double t, double frequency, double decay, double duration) {
        if (t <= 0 || t >= duration) {
            return 0;
        }
        double rise = Math.min(1, t / (0.1 * duration));
        double fall = Math.min(1, (duration - t) / (0.1 * duration));
        return Math.sin(2 * Math.PI * frequency * t) * Math.exp(-decay * t) * rise * fall;
    }
}
