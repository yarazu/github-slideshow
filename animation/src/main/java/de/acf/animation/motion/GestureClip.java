package de.acf.animation.motion;

import de.acf.animation.keyframe.Track;
import de.acf.animation.pose.Channel;
import de.acf.animation.pose.Pose;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

/**
 * Eine Bewegungsvorlage aus Keyframe-Spuren, die additiv auf eine Pose gelegt wird.
 * Alle Spuren beginnen und enden bei 0, damit die Geste weich ein- und ausläuft.
 */
public final class GestureClip {

    private final String name;
    private final Map<Channel, Track> offsets;
    private final double duration;

    public GestureClip(String name, Map<Channel, Track> offsets) {
        this.name = name;
        this.offsets = Collections.unmodifiableMap(new EnumMap<>(offsets));
        this.duration = offsets.values().stream().mapToDouble(Track::endTime).max().orElse(0);
    }

    public String name() {
        return name;
    }

    public double duration() {
        return duration;
    }

    public Map<Channel, Track> offsets() {
        return offsets;
    }

    /** Addiert die Werte der Geste zum Zeitpunkt {@code localTime} (Sekunden ab Gestenbeginn). */
    public void applyTo(Pose pose, double localTime) {
        if (localTime < 0 || localTime > duration) {
            return;
        }
        for (Map.Entry<Channel, Track> entry : offsets.entrySet()) {
            pose.add(entry.getKey(), entry.getValue().valueAt(localTime));
        }
    }
}
