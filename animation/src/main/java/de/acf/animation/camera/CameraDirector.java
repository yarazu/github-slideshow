package de.acf.animation.camera;

import de.acf.animation.easing.Easing;
import de.acf.animation.motion.CharacterAnimator;
import de.acf.core.story.Emotion;
import de.acf.core.timeline.LineTiming;
import de.acf.core.timeline.SceneTiming;
import de.acf.core.timeline.Staging;

import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;

/**
 * Kameraführung einer Szene: Grundbewegung aus der Story ({@code camera}: statisch,
 * Heranfahren, Herausfahren, Schwenk), kurzer Zoom auf überraschte Sprecher und
 * Wackeln bei einer Landung. Ergebnis ist immer innerhalb der Welt begrenzt.
 */
public final class CameraDirector {

    /** Zusätzlicher Zoom bei einem überraschten Sprecher. */
    static final double PUNCH_ZOOM = 0.15;
    private static final double PUNCH_FOCUS = 0.6;
    private static final double PUNCH_ATTACK = 0.28;
    private static final double PUNCH_RELEASE = 0.45;
    private static final double SHAKE_AMPLITUDE = 16;
    private static final double SHAKE_DURATION = 0.6;

    private record Punch(String speaker, double start, double end) {

        double weight(double t) {
            if (t < start || t > end + PUNCH_RELEASE) {
                return 0;
            }
            double attack = Easing.EASE_OUT_BACK.apply((t - start) / PUNCH_ATTACK);
            double release = 1 - Easing.EASE_IN_OUT_SINE.apply((t - end) / PUNCH_RELEASE);
            return t <= end ? attack : Math.min(attack, release);
        }
    }

    private final double sceneStart;
    private final double moveDuration;
    private final Easing moveEasing;
    private final Camera from;
    private final Camera to;
    private final List<Punch> punches;
    private final double[] landings;
    private final List<CharacterAnimator> characters;

    public CameraDirector(SceneTiming timing, List<CharacterAnimator> characters) {
        this.sceneStart = timing.start();
        this.characters = List.copyOf(characters);
        double duration = timing.duration();
        double groupX = characters.isEmpty() ? Staging.WORLD_WIDTH / 2
                : timing.scene().characters().stream()
                .mapToDouble(p -> Staging.worldX(p.position())).average().orElse(Staging.WORLD_WIDTH / 2);
        double middleX = Staging.WORLD_WIDTH / 2;
        double middleY = Staging.FRAME_HEIGHT / 2;
        double focusX = (middleX + groupX) / 2;
        switch (timing.scene().camera()) {
            case PUSH_IN -> {
                from = new Camera(middleX, middleY, 1);
                to = new Camera(focusX, middleY - 60, 1.14);
                moveDuration = duration;
                moveEasing = Easing.EASE_IN_OUT_SINE;
            }
            case PULL_OUT -> {
                from = new Camera(focusX, middleY - 60, 1.18);
                to = new Camera(middleX, middleY, 1);
                moveDuration = duration;
                moveEasing = Easing.EASE_IN_OUT_SINE;
            }
            case PAN_RIGHT -> {
                from = new Camera(Staging.FRAME_WIDTH / 2, middleY, 1);
                to = new Camera(middleX, middleY, 1);
                moveDuration = Math.min(3.2, 0.6 * duration);
                moveEasing = Easing.EASE_IN_OUT_CUBIC;
            }
            case PAN_LEFT -> {
                from = new Camera(Staging.WORLD_WIDTH - Staging.FRAME_WIDTH / 2, middleY, 1);
                to = new Camera(middleX, middleY, 1);
                moveDuration = Math.min(3.2, 0.6 * duration);
                moveEasing = Easing.EASE_IN_OUT_CUBIC;
            }
            default -> {
                from = new Camera(middleX, middleY, 1);
                to = from;
                moveDuration = 0;
                moveEasing = Easing.LINEAR;
            }
        }
        this.punches = buildPunches(timing);
        this.landings = characters.stream()
                .filter(c -> c.rig().canWalk() && c.movement().fall() != null)
                .mapToDouble(c -> c.sceneStart() + c.movement().fall().landing())
                .toArray();
    }

    private static List<Punch> buildPunches(SceneTiming timing) {
        List<Punch> result = new ArrayList<>();
        for (LineTiming line : timing.lines()) {
            if (line.line().emotion() != Emotion.SURPRISED) {
                continue;
            }
            if (!result.isEmpty()) {
                Punch last = result.get(result.size() - 1);
                if (last.speaker().equals(line.speaker()) && line.start() - last.end() < 0.8) {
                    result.set(result.size() - 1, new Punch(last.speaker(), last.start(), line.end()));
                    continue;
                }
            }
            result.add(new Punch(line.speaker(), line.start(), line.end()));
        }
        return List.copyOf(result);
    }

    /** Kamera zum Zeitpunkt {@code t} in Sekunden ab Videostart. */
    public Camera cameraAt(double t) {
        double local = t - sceneStart;
        double u = moveDuration <= 0 ? 1 : Math.max(0, Math.min(1, local / moveDuration));
        double e = moveEasing.apply(u);
        double x = Easing.lerp(from.centerX(), to.centerX(), e);
        double y = Easing.lerp(from.centerY(), to.centerY(), e);
        double zoom = Easing.lerp(from.zoom(), to.zoom(), e);

        for (Punch punch : punches) {
            double w = punch.weight(t);
            if (w <= 0) {
                continue;
            }
            Point2D face = faceOf(punch.speaker(), t);
            if (face != null) {
                double focus = PUNCH_FOCUS * Math.max(0, Math.min(1, w));
                x = Easing.lerp(x, face.getX(), focus);
                y = Easing.lerp(y, face.getY() + 150, focus);
            }
            zoom *= 1 + PUNCH_ZOOM * w;
        }

        for (double landing : landings) {
            double tau = t - landing;
            if (tau < 0 || tau > SHAKE_DURATION) {
                continue;
            }
            double decay = Math.exp(-6 * tau);
            x += SHAKE_AMPLITUDE * decay * Math.sin(2 * Math.PI * 13 * tau);
            y += SHAKE_AMPLITUDE * decay * Math.sin(2 * Math.PI * 17 * tau + 1);
            zoom *= 1 + 0.04 * decay;
        }
        return new Camera(x, y, zoom).clamped();
    }

    private Point2D faceOf(String id, double t) {
        for (CharacterAnimator character : characters) {
            if (character.id().equals(id)) {
                return character.facePoint(t);
            }
        }
        return null;
    }

    /** Für Tests: Zeitpunkte der Landungen (Sekunden ab Videostart). */
    double[] landings() {
        return landings.clone();
    }
}
