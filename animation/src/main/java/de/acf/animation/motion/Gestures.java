package de.acf.animation.motion;

import de.acf.animation.easing.Easing;
import de.acf.animation.keyframe.Track;
import de.acf.animation.pose.Channel;
import de.acf.core.story.Action;

import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;

/** Bibliothek der Gesten als Keyframe-Animationen mit Easing. */
public final class Gestures {

    /** Erklärende Geste mit dem rechten Arm (Bildseite), Unterarm angehoben. */
    public static final GestureClip EXPLAIN = explain();
    /** Schulterzucken mit beiden Armen, Kopf zur Seite. */
    public static final GestureClip SHRUG = shrug();
    /** Jubeln: beide Arme hoch, zwei kleine Hüpfer. */
    public static final GestureClip CHEER = cheer();
    /** Freudiges Wippen einer Drohne. */
    public static final GestureClip DRONE_BOUNCE = droneBounce();

    private Gestures() {
    }

    /** Passende Geste zu einer Aktion; {@code walker} = Figur mit Armen und Beinen. */
    public static Optional<GestureClip> forAction(Action action, boolean walker) {
        if (!walker) {
            return action == Action.GESTURE || action == Action.SHRUG || action == Action.CHEER
                    ? Optional.of(DRONE_BOUNCE) : Optional.empty();
        }
        return switch (action) {
            case GESTURE -> Optional.of(EXPLAIN);
            case SHRUG -> Optional.of(SHRUG);
            case CHEER -> Optional.of(CHEER);
            case TALK, WALK -> Optional.empty();
        };
    }

    private static GestureClip explain() {
        Map<Channel, Track> t = new EnumMap<>(Channel.class);
        t.put(Channel.SHOULDER_R, Track.builder(0)
                .key(0.30, 26, Easing.EASE_OUT_BACK)
                .key(0.80, 19, Easing.EASE_IN_OUT_SINE)
                .key(1.30, 27, Easing.EASE_IN_OUT_SINE)
                .key(1.75, 0, Easing.EASE_IN_OUT_QUAD).build());
        t.put(Channel.ELBOW_R, Track.builder(0)
                .key(0.30, 104, Easing.EASE_OUT_BACK)
                .key(0.80, 90, Easing.EASE_IN_OUT_SINE)
                .key(1.30, 108, Easing.EASE_IN_OUT_SINE)
                .key(1.75, 0, Easing.EASE_IN_OUT_QUAD).build());
        t.put(Channel.HEAD_TILT, Track.builder(0)
                .key(0.35, -4, Easing.EASE_IN_OUT_SINE)
                .hold(1.30)
                .key(1.75, 0, Easing.EASE_IN_OUT_SINE).build());
        t.put(Channel.BODY_LEAN, Track.builder(0)
                .key(0.35, -2, Easing.EASE_IN_OUT_SINE)
                .hold(1.30)
                .key(1.75, 0, Easing.EASE_IN_OUT_SINE).build());
        return new GestureClip("erklären", t);
    }

    private static GestureClip shrug() {
        Map<Channel, Track> t = new EnumMap<>(Channel.class);
        for (Channel shoulder : new Channel[] {Channel.SHOULDER_L, Channel.SHOULDER_R}) {
            t.put(shoulder, Track.builder(0)
                    .key(0.25, 38, Easing.EASE_OUT_BACK)
                    .hold(1.0)
                    .key(1.5, 0, Easing.EASE_IN_OUT_QUAD).build());
        }
        for (Channel elbow : new Channel[] {Channel.ELBOW_L, Channel.ELBOW_R}) {
            t.put(elbow, Track.builder(0)
                    .key(0.25, 72, Easing.EASE_OUT_BACK)
                    .hold(1.0)
                    .key(1.5, 0, Easing.EASE_IN_OUT_QUAD).build());
        }
        t.put(Channel.HEAD_TILT, Track.builder(0)
                .key(0.3, 8, Easing.EASE_OUT_QUAD)
                .hold(1.0)
                .key(1.5, 0, Easing.EASE_IN_OUT_SINE).build());
        t.put(Channel.HEAD_BOB, Track.builder(0)
                .key(0.25, 8, Easing.EASE_OUT_QUAD)
                .hold(1.0)
                .key(1.5, 0, Easing.EASE_IN_OUT_SINE).build());
        t.put(Channel.BROW_RAISE, Track.builder(0)
                .key(0.25, 0.5, Easing.EASE_OUT_QUAD)
                .hold(1.0)
                .key(1.5, 0, Easing.EASE_IN_OUT_SINE).build());
        return new GestureClip("Schulterzucken", t);
    }

    private static GestureClip cheer() {
        Map<Channel, Track> t = new EnumMap<>(Channel.class);
        for (Channel shoulder : new Channel[] {Channel.SHOULDER_L, Channel.SHOULDER_R}) {
            t.put(shoulder, Track.builder(0)
                    .key(0.22, 140, Easing.EASE_OUT_BACK)
                    .key(0.45, 150, Easing.EASE_IN_OUT_SINE)
                    .key(0.70, 132, Easing.EASE_IN_OUT_SINE)
                    .key(0.95, 150, Easing.EASE_IN_OUT_SINE)
                    .key(1.20, 140, Easing.EASE_IN_OUT_SINE)
                    .key(1.60, 0, Easing.EASE_IN_OUT_QUAD).build());
        }
        for (Channel elbow : new Channel[] {Channel.ELBOW_L, Channel.ELBOW_R}) {
            t.put(elbow, Track.builder(0)
                    .key(0.22, -10, Easing.EASE_OUT_QUAD)
                    .hold(1.20)
                    .key(1.60, 0, Easing.EASE_IN_OUT_QUAD).build());
        }
        t.put(Channel.LIFT, Track.builder(0)
                .hold(0.20)
                .key(0.42, -48, Easing.EASE_OUT_QUAD)
                .key(0.62, 0, Easing.EASE_IN_QUAD)
                .key(0.78, -22, Easing.EASE_OUT_QUAD)
                .key(0.92, 0, Easing.EASE_IN_QUAD).build());
        for (Channel hip : new Channel[] {Channel.HIP_L, Channel.HIP_R}) {
            t.put(hip, Track.builder(0)
                    .hold(0.20)
                    .key(0.42, 7, Easing.EASE_OUT_QUAD)
                    .key(0.62, 0, Easing.EASE_IN_QUAD)
                    .key(0.78, 4, Easing.EASE_OUT_QUAD)
                    .key(0.92, 0, Easing.EASE_IN_QUAD).build());
        }
        return new GestureClip("jubeln", t);
    }

    private static GestureClip droneBounce() {
        Map<Channel, Track> t = new EnumMap<>(Channel.class);
        t.put(Channel.LIFT, Track.builder(0)
                .key(0.20, -30, Easing.EASE_OUT_QUAD)
                .key(0.45, 0, Easing.EASE_IN_QUAD)
                .key(0.65, -14, Easing.EASE_OUT_QUAD)
                .key(0.85, 0, Easing.EASE_IN_QUAD).build());
        t.put(Channel.HEAD_TILT, Track.builder(0)
                .key(0.2, 8, Easing.EASE_IN_OUT_SINE)
                .key(0.45, -8, Easing.EASE_IN_OUT_SINE)
                .key(0.7, 4, Easing.EASE_IN_OUT_SINE)
                .key(0.9, 0, Easing.EASE_IN_OUT_SINE).build());
        return new GestureClip("wippen", t);
    }
}
