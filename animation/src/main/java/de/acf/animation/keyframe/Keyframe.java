package de.acf.animation.keyframe;

import de.acf.animation.easing.Easing;

/**
 * Ein Schlüsselbild einer Animationsspur.
 *
 * @param time   Zeitpunkt in Sekunden
 * @param value  Wert zu diesem Zeitpunkt
 * @param easing wie der Wert vom vorherigen Schlüsselbild hierher interpoliert wird
 */
public record Keyframe(double time, double value, Easing easing) {

    public Keyframe {
        if (Double.isNaN(time) || Double.isNaN(value)) {
            throw new IllegalArgumentException("Keyframe mit NaN");
        }
        easing = easing == null ? Easing.LINEAR : easing;
    }
}
