package de.acf.animation.keyframe;

import de.acf.animation.easing.Easing;

import java.util.ArrayList;
import java.util.List;

/**
 * Animationsspur aus Schlüsselbildern. Zwischen zwei Schlüsselbildern wird mit
 * dem Easing des späteren Schlüsselbilds interpoliert; vor dem ersten und nach
 * dem letzten Schlüsselbild bleibt der Wert konstant. Unveränderlich und threadsicher.
 */
public final class Track {

    private final double[] times;
    private final double[] values;
    private final Easing[] easings;

    private Track(List<Keyframe> keyframes) {
        int n = keyframes.size();
        times = new double[n];
        values = new double[n];
        easings = new Easing[n];
        for (int i = 0; i < n; i++) {
            Keyframe k = keyframes.get(i);
            times[i] = k.time();
            values[i] = k.value();
            easings[i] = k.easing();
        }
    }

    /** Spur mit konstantem Wert. */
    public static Track constant(double value) {
        return builder(value).build();
    }

    /** Beginnt eine Spur mit dem Wert {@code initial} bei t = 0. */
    public static Builder builder(double initial) {
        return new Builder(initial);
    }

    public double valueAt(double t) {
        int n = times.length;
        if (t <= times[0]) {
            return values[0];
        }
        if (t >= times[n - 1]) {
            return values[n - 1];
        }
        int low = 0;
        int high = n - 1;
        while (high - low > 1) {
            int mid = (low + high) >>> 1;
            if (times[mid] <= t) {
                low = mid;
            } else {
                high = mid;
            }
        }
        double span = times[high] - times[low];
        double u = span <= 0 ? 1 : (t - times[low]) / span;
        return Easing.lerp(values[low], values[high], easings[high].apply(u));
    }

    public double startTime() {
        return times[0];
    }

    public double endTime() {
        return times[times.length - 1];
    }

    public int size() {
        return times.length;
    }

    /** Baut eine Spur schrittweise auf; Zeiten müssen aufsteigend sein. */
    public static final class Builder {

        private final List<Keyframe> keyframes = new ArrayList<>();

        private Builder(double initial) {
            keyframes.add(new Keyframe(0, initial, Easing.LINEAR));
        }

        /** Fügt ein Schlüsselbild hinzu. Gleiche Zeitpunkte überschreiben das vorherige. */
        public Builder key(double time, double value, Easing easing) {
            Keyframe last = keyframes.get(keyframes.size() - 1);
            if (time < last.time()) {
                throw new IllegalArgumentException("Keyframes müssen zeitlich aufsteigend sein: "
                        + time + " < " + last.time());
            }
            if (time == last.time() && keyframes.size() > 1) {
                keyframes.set(keyframes.size() - 1, new Keyframe(time, value, easing));
            } else if (time == last.time()) {
                keyframes.set(0, new Keyframe(time, value, Easing.LINEAR));
            } else {
                keyframes.add(new Keyframe(time, value, easing));
            }
            return this;
        }

        /** Hält den aktuellen Wert bis {@code time}. */
        public Builder hold(double time) {
            Keyframe last = keyframes.get(keyframes.size() - 1);
            if (time > last.time()) {
                keyframes.add(new Keyframe(time, last.value(), Easing.LINEAR));
            }
            return this;
        }

        /** Übergang ab {@code start} über {@code duration} Sekunden zum Wert {@code value}. */
        public Builder transition(double start, double duration, double value, Easing easing) {
            hold(start);
            Keyframe last = keyframes.get(keyframes.size() - 1);
            double end = Math.max(start + Math.max(duration, 1e-3), last.time() + 1e-3);
            return key(end, value, easing);
        }

        public double lastTime() {
            return keyframes.get(keyframes.size() - 1).time();
        }

        public double lastValue() {
            return keyframes.get(keyframes.size() - 1).value();
        }

        public Track build() {
            return new Track(keyframes);
        }
    }
}
