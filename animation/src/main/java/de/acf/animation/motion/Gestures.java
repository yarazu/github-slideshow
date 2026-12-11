package de.acf.animation.motion;

import de.acf.animation.easing.Easing;
import de.acf.animation.keyframe.Track;
import de.acf.animation.pose.Channel;
import de.acf.core.story.Gesture;
import de.acf.core.story.HeadMove;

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

    /** Aufspringen bzw. Hüpfer mit Armschwung. */
    public static final GestureClip JUMP_UP = jumpUp();
    /** Kopfdrehen: nach links, dann nach rechts schauen. */
    public static final GestureClip HEAD_TURN = headTurn();
    /** Zweimal nicken. */
    public static final GestureClip NOD = nod();
    /** Kopfschütteln. */
    public static final GestureClip HEAD_SHAKE = headShake();

    /**
     * Armgeste für eine Dialogzeile.
     *
     * @param walker    Figur mit Armen und Beinen (Drohnen wippen stattdessen)
     * @param direction Richtung zum Gegenüber (-1 links, 1 rechts, 0 keins)
     */
    public static Optional<GestureClip> forGesture(Gesture gesture, boolean walker, double direction) {
        if (gesture == null || gesture == Gesture.NONE) {
            return Optional.empty();
        }
        if (!walker) {
            return Optional.of(DRONE_BOUNCE);
        }
        int side = direction < 0 ? -1 : 1;
        return Optional.of(switch (gesture) {
            case EXPLAIN -> EXPLAIN;
            case SHRUG -> SHRUG;
            case CHEER -> CHEER;
            case POINT -> side < 0 ? POINT_LEFT : POINT_RIGHT;
            case WAVE -> side < 0 ? WAVE_LEFT : WAVE_RIGHT;
            case NONE -> throw new IllegalStateException();
        });
    }

    /** Kopfbewegung für eine Dialogzeile (für Menschen und Drohnen). */
    public static Optional<GestureClip> forHead(HeadMove head) {
        if (head == null) {
            return Optional.empty();
        }
        return switch (head) {
            case TURN -> Optional.of(HEAD_TURN);
            case NOD -> Optional.of(NOD);
            case SHAKE -> Optional.of(HEAD_SHAKE);
            case NONE -> Optional.empty();
        };
    }

    /** Erschrecken: Zurückzucken weg von {@code direction} (Richtung zum Auslöser), Arme hoch. */
    public static GestureClip startle(double direction, boolean walker) {
        double away = direction < 0 ? 1 : -1;
        Map<Channel, Track> t = new EnumMap<>(Channel.class);
        t.put(Channel.X, Track.builder(0)
                .key(0.14, away * 70, Easing.EASE_OUT_QUAD)
                .hold(0.9)
                .key(1.4, 0, Easing.EASE_IN_OUT_SINE).build());
        t.put(Channel.LIFT, Track.builder(0)
                .key(0.12, walker ? -42 : -70, Easing.EASE_OUT_QUAD)
                .key(0.32, 0, Easing.EASE_IN_QUAD).build());
        t.put(Channel.EYE_WIDE, Track.builder(0)
                .key(0.08, 1, Easing.EASE_OUT_QUAD).hold(0.9).key(1.3, 0, Easing.EASE_IN_OUT_SINE).build());
        t.put(Channel.MOUTH_ROUND, Track.builder(0)
                .key(0.08, 1, Easing.EASE_OUT_QUAD).hold(0.6).key(0.9, 0, Easing.EASE_IN_OUT_SINE).build());
        t.put(Channel.BROW_RAISE, Track.builder(0)
                .key(0.08, 1, Easing.EASE_OUT_QUAD).hold(0.9).key(1.3, 0, Easing.EASE_IN_OUT_SINE).build());
        if (walker) {
            for (Channel shoulder : new Channel[] {Channel.SHOULDER_L, Channel.SHOULDER_R}) {
                t.put(shoulder, Track.builder(0)
                        .key(0.14, 118, Easing.EASE_OUT_BACK).hold(0.9)
                        .key(1.4, 0, Easing.EASE_IN_OUT_QUAD).build());
            }
            for (Channel elbow : new Channel[] {Channel.ELBOW_L, Channel.ELBOW_R}) {
                t.put(elbow, Track.builder(0)
                        .key(0.14, 75, Easing.EASE_OUT_BACK).hold(0.9)
                        .key(1.4, 0, Easing.EASE_IN_OUT_QUAD).build());
            }
            t.put(Channel.BODY_LEAN, Track.builder(0)
                    .key(0.14, away * 7, Easing.EASE_OUT_QUAD).hold(0.9)
                    .key(1.4, 0, Easing.EASE_IN_OUT_SINE).build());
        }
        return new GestureClip("erschrecken", t);
    }

    private static final GestureClip POINT_LEFT = point(-1);
    private static final GestureClip POINT_RIGHT = point(1);
    private static final GestureClip WAVE_LEFT = wave(-1);
    private static final GestureClip WAVE_RIGHT = wave(1);

    /** Zeigen: Arm auf der Seite {@code side} (-1 links, 1 rechts im Bild) waagerecht ausgestreckt. */
    private static GestureClip point(int side) {
        Map<Channel, Track> t = new EnumMap<>(Channel.class);
        Channel shoulder = side < 0 ? Channel.SHOULDER_L : Channel.SHOULDER_R;
        Channel elbow = side < 0 ? Channel.ELBOW_L : Channel.ELBOW_R;
        t.put(shoulder, Track.builder(0)
                .key(0.28, 84, Easing.EASE_OUT_BACK)
                .key(0.6, 80, Easing.EASE_IN_OUT_SINE)
                .key(0.9, 86, Easing.EASE_IN_OUT_SINE)
                .hold(1.45)
                .key(1.9, 0, Easing.EASE_IN_OUT_QUAD).build());
        t.put(elbow, Track.builder(0)
                .key(0.28, -12, Easing.EASE_OUT_QUAD)
                .hold(1.45)
                .key(1.9, 0, Easing.EASE_IN_OUT_QUAD).build());
        t.put(Channel.BODY_LEAN, Track.builder(0)
                .key(0.3, 3 * side, Easing.EASE_OUT_QUAD).hold(1.45)
                .key(1.9, 0, Easing.EASE_IN_OUT_SINE).build());
        return new GestureClip("zeigen", t);
    }

    /** Winken mit dem Arm auf der Seite {@code side}. */
    private static GestureClip wave(int side) {
        Map<Channel, Track> t = new EnumMap<>(Channel.class);
        Channel shoulder = side < 0 ? Channel.SHOULDER_L : Channel.SHOULDER_R;
        Channel elbow = side < 0 ? Channel.ELBOW_L : Channel.ELBOW_R;
        t.put(shoulder, Track.builder(0)
                .key(0.3, 135, Easing.EASE_OUT_BACK)
                .hold(1.6)
                .key(2.0, 0, Easing.EASE_IN_OUT_QUAD).build());
        Track.Builder e = Track.builder(0).key(0.3, 20, Easing.EASE_OUT_QUAD);
        double time = 0.3;
        for (int i = 0; i < 4; i++) {
            e.key(time + 0.16, -28, Easing.EASE_IN_OUT_SINE);
            e.key(time + 0.32, 22, Easing.EASE_IN_OUT_SINE);
            time += 0.32;
        }
        t.put(elbow, e.key(2.0, 0, Easing.EASE_IN_OUT_QUAD).build());
        t.put(Channel.HEAD_TILT, Track.builder(0)
                .key(0.3, 4 * side, Easing.EASE_IN_OUT_SINE).hold(1.6)
                .key(2.0, 0, Easing.EASE_IN_OUT_SINE).build());
        return new GestureClip("winken", t);
    }

    private static GestureClip jumpUp() {
        Map<Channel, Track> t = new EnumMap<>(Channel.class);
        t.put(Channel.LIFT, Track.builder(0)
                .key(0.12, 10, Easing.EASE_OUT_QUAD)
                .key(0.34, -78, Easing.EASE_OUT_QUAD)
                .key(0.56, 0, Easing.EASE_IN_QUAD)
                .key(0.66, 8, Easing.EASE_OUT_QUAD)
                .key(0.8, 0, Easing.EASE_IN_OUT_SINE).build());
        for (Channel shoulder : new Channel[] {Channel.SHOULDER_L, Channel.SHOULDER_R}) {
            t.put(shoulder, Track.builder(0)
                    .key(0.3, 70, Easing.EASE_OUT_QUAD)
                    .key(0.9, 0, Easing.EASE_IN_OUT_QUAD).build());
        }
        for (Channel hip : new Channel[] {Channel.HIP_L, Channel.HIP_R}) {
            t.put(hip, Track.builder(0)
                    .key(0.34, 8, Easing.EASE_OUT_QUAD)
                    .key(0.56, 0, Easing.EASE_IN_QUAD).build());
        }
        t.put(Channel.EYE_WIDE, Track.builder(0)
                .key(0.2, 0.6, Easing.EASE_OUT_QUAD).key(0.9, 0, Easing.EASE_IN_OUT_SINE).build());
        return new GestureClip("aufspringen", t);
    }

    private static GestureClip headTurn() {
        Map<Channel, Track> t = new EnumMap<>(Channel.class);
        t.put(Channel.LOOK_X, Track.builder(0)
                .key(0.35, -1.6, Easing.EASE_IN_OUT_SINE).hold(0.7)
                .key(1.2, 1.6, Easing.EASE_IN_OUT_SINE).hold(1.55)
                .key(1.9, 0, Easing.EASE_IN_OUT_SINE).build());
        t.put(Channel.FACE_TURN, Track.builder(0)
                .key(0.35, -0.75, Easing.EASE_IN_OUT_SINE).hold(0.7)
                .key(1.2, 0.75, Easing.EASE_IN_OUT_SINE).hold(1.55)
                .key(1.9, 0, Easing.EASE_IN_OUT_SINE).build());
        t.put(Channel.HEAD_TILT, Track.builder(0)
                .key(0.35, -4, Easing.EASE_IN_OUT_SINE).hold(0.7)
                .key(1.2, 4, Easing.EASE_IN_OUT_SINE).hold(1.55)
                .key(1.9, 0, Easing.EASE_IN_OUT_SINE).build());
        return new GestureClip("Kopfdrehen", t);
    }

    private static GestureClip nod() {
        Map<Channel, Track> t = new EnumMap<>(Channel.class);
        t.put(Channel.HEAD_BOB, Track.builder(0)
                .key(0.18, 14, Easing.EASE_IN_OUT_SINE).key(0.36, 0, Easing.EASE_IN_OUT_SINE)
                .key(0.54, 14, Easing.EASE_IN_OUT_SINE).key(0.72, 0, Easing.EASE_IN_OUT_SINE).build());
        t.put(Channel.LOOK_Y, Track.builder(0)
                .key(0.18, 0.4, Easing.EASE_IN_OUT_SINE).key(0.36, 0, Easing.EASE_IN_OUT_SINE)
                .key(0.54, 0.4, Easing.EASE_IN_OUT_SINE).key(0.72, 0, Easing.EASE_IN_OUT_SINE).build());
        return new GestureClip("nicken", t);
    }

    private static GestureClip headShake() {
        Map<Channel, Track> t = new EnumMap<>(Channel.class);
        Track.Builder turn = Track.builder(0);
        Track.Builder look = Track.builder(0);
        double time = 0;
        for (int i = 0; i < 3; i++) {
            turn.key(time + 0.14, -0.45, Easing.EASE_IN_OUT_SINE).key(time + 0.28, 0.45, Easing.EASE_IN_OUT_SINE);
            look.key(time + 0.14, -0.5, Easing.EASE_IN_OUT_SINE).key(time + 0.28, 0.5, Easing.EASE_IN_OUT_SINE);
            time += 0.28;
        }
        t.put(Channel.FACE_TURN, turn.key(time + 0.18, 0, Easing.EASE_IN_OUT_SINE).build());
        t.put(Channel.LOOK_X, look.key(time + 0.18, 0, Easing.EASE_IN_OUT_SINE).build());
        return new GestureClip("Kopfschütteln", t);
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
