package de.acf.animation.easing;

/**
 * Easing-Funktionen: bilden einen linearen Fortschritt {@code t} (0..1) auf einen
 * beschleunigten/abgebremsten Fortschritt ab. {@code apply(0) = 0}, {@code apply(1) = 1}.
 * Formeln nach https://easings.net (Andrey Sitnik, Ivan Solovev).
 */
public enum Easing {
    LINEAR {
        @Override
        double ease(double t) {
            return t;
        }
    },
    /** Hält den Startwert bis zum Ende des Abschnitts (Sprung). */
    HOLD {
        @Override
        double ease(double t) {
            return t >= 1 ? 1 : 0;
        }
    },
    EASE_IN_QUAD {
        @Override
        double ease(double t) {
            return t * t;
        }
    },
    EASE_OUT_QUAD {
        @Override
        double ease(double t) {
            return 1 - (1 - t) * (1 - t);
        }
    },
    EASE_IN_OUT_QUAD {
        @Override
        double ease(double t) {
            return t < 0.5 ? 2 * t * t : 1 - Math.pow(-2 * t + 2, 2) / 2;
        }
    },
    EASE_OUT_CUBIC {
        @Override
        double ease(double t) {
            return 1 - Math.pow(1 - t, 3);
        }
    },
    EASE_IN_OUT_CUBIC {
        @Override
        double ease(double t) {
            return t < 0.5 ? 4 * t * t * t : 1 - Math.pow(-2 * t + 2, 3) / 2;
        }
    },
    EASE_IN_OUT_SINE {
        @Override
        double ease(double t) {
            return -(Math.cos(Math.PI * t) - 1) / 2;
        }
    },
    /** Schießt leicht über das Ziel hinaus und federt zurück. */
    EASE_OUT_BACK {
        @Override
        double ease(double t) {
            double c1 = 1.70158;
            double c3 = c1 + 1;
            return 1 + c3 * Math.pow(t - 1, 3) + c1 * Math.pow(t - 1, 2);
        }
    };

    abstract double ease(double t);

    /** Wendet die Funktion an; Werte außerhalb von 0..1 werden begrenzt. */
    public double apply(double t) {
        if (t <= 0) {
            return 0;
        }
        if (t >= 1) {
            return 1;
        }
        return ease(t);
    }

    /** Glatter Übergang 0..1 zwischen {@code edge0} und {@code edge1} (Hermite). */
    public static double smoothstep(double edge0, double edge1, double x) {
        if (edge1 == edge0) {
            return x < edge0 ? 0 : 1;
        }
        double t = Math.max(0, Math.min(1, (x - edge0) / (edge1 - edge0)));
        return t * t * (3 - 2 * t);
    }

    public static double lerp(double a, double b, double t) {
        return a + (b - a) * t;
    }
}
