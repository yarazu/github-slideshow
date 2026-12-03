package de.acf.animation.motion;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/**
 * Zeitpunkte, an denen eine Figur blinzelt: alle 2,2 bis 5 Sekunden, gelegentlich doppelt.
 * Deterministisch aus einem Startwert berechnet, damit jedes Rendern gleich aussieht.
 */
public final class BlinkSchedule {

    static final double BLINK_DURATION = 0.16;

    private final double[] times;

    private BlinkSchedule(double[] times) {
        this.times = times;
    }

    public static BlinkSchedule generate(long seed, double duration) {
        SplittableRandom random = new SplittableRandom(seed);
        List<Double> times = new ArrayList<>();
        double cursor = 0.6 + random.nextDouble() * 1.4;
        while (cursor < duration) {
            times.add(cursor);
            if (random.nextDouble() < 0.15) {
                cursor += 0.3;
                times.add(cursor);
            }
            cursor += 2.2 + random.nextDouble() * 2.8;
        }
        return new BlinkSchedule(times.stream().mapToDouble(Double::doubleValue).toArray());
    }

    /** Wie weit die Augen geschlossen sind (0 = offen, 1 = zu). */
    public double closedness(double t) {
        for (double start : times) {
            if (t < start) {
                return 0;
            }
            if (t < start + BLINK_DURATION) {
                double u = (t - start) / BLINK_DURATION;
                return u < 0.45 ? u / 0.45 : (1 - u) / 0.55;
            }
        }
        return 0;
    }

    public int count() {
        return times.length;
    }
}
