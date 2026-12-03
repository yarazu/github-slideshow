package de.acf.animation.motion;

import de.acf.animation.easing.Easing;
import de.acf.animation.keyframe.Track;
import de.acf.core.story.Action;
import de.acf.core.story.DialogLine;
import de.acf.core.story.Entrance;
import de.acf.core.story.Placement;
import de.acf.core.timeline.LineTiming;
import de.acf.core.timeline.SceneTiming;
import de.acf.core.timeline.Staging;

import java.util.ArrayList;
import java.util.List;

/**
 * Wege einer Figur innerhalb einer Szene: Auftritt (Gehen, Fliegen, Fallen) und
 * Gänge während Dialogzeilen. Zeiten relativ zum Szenenbeginn, Positionen in Weltkoordinaten.
 *
 * @param x      Spur der x-Position
 * @param y      Spur der y-Position (Mensch: Fußsohle, Drohne: Körpermitte)
 * @param squash Spur der Stauchung (Landung nach einem Fall)
 * @param walks  Gehabschnitte (für den Schrittzyklus)
 * @param fall   Fall-Auftritt oder {@code null}
 */
public record Movement(Track x, Track y, Track squash, List<Walk> walks, Fall fall) {

    /** Schwebehöhe (Körpermitte) einer Drohne. */
    public static final double HOVER_Y = 860;

    /** Ein Gehabschnitt von {@code fromX} nach {@code toX}. */
    public record Walk(double start, double end, double fromX, double toX) {

        public double direction() {
            return Math.signum(toX - fromX);
        }
    }

    /** Ein Fall von oben mit Landung zum Zeitpunkt {@code landing}. */
    public record Fall(double start, double landing, double end) {
    }

    public Movement {
        walks = List.copyOf(walks);
    }

    /** Plant die Wege einer Figur für eine Szene. */
    public static Movement plan(SceneTiming timing, Placement placement, boolean walker) {
        double home = Staging.worldX(placement.position());
        Entrance entrance = placement.entrance();
        double startX = Staging.worldX(Staging.entranceStart(entrance, placement.position()));
        Track.Builder x = Track.builder(startX);
        Track.Builder y = Track.builder(walker ? Staging.GROUND_Y : HOVER_Y);
        Track.Builder squash = Track.builder(1);
        List<Walk> walks = new ArrayList<>();
        Fall fall = null;

        switch (entrance) {
            case FROM_LEFT, FROM_RIGHT -> {
                double duration = Staging.entranceDuration(entrance, placement.position());
                if (walker) {
                    addWalk(x, walks, 0, startX, home, duration);
                } else {
                    x.key(duration, home, Easing.EASE_OUT_CUBIC);
                }
            }
            case FALL -> {
                if (walker) {
                    y.key(0, -120, Easing.LINEAR);
                    y.key(Staging.FALL_LANDING, Staging.GROUND_Y, Easing.EASE_IN_QUAD);
                    squash.hold(Staging.FALL_LANDING)
                            .key(Staging.FALL_LANDING + 0.10, 0.80, Easing.EASE_OUT_QUAD)
                            .key(Staging.FALL_LANDING + 0.28, 1.06, Easing.EASE_OUT_QUAD)
                            .key(Staging.FALL_DURATION, 1.0, Easing.EASE_IN_OUT_SINE);
                    fall = new Fall(0, Staging.FALL_LANDING, Staging.FALL_DURATION);
                } else {
                    y.key(0, -300, Easing.LINEAR);
                    y.key(1.0, HOVER_Y, Easing.EASE_OUT_CUBIC);
                }
            }
            case NONE -> {
                // steht bereits auf der Position
            }
        }

        double current = home;
        double sceneStart = timing.start();
        for (LineTiming line : timing.lines()) {
            DialogLine dialog = line.line();
            if (!dialog.speaker().equals(placement.id()) || dialog.action() != Action.WALK
                    || dialog.to() == null) {
                continue;
            }
            double target = Staging.worldX(dialog.to());
            double start = Math.max(line.start() - sceneStart, x.lastTime());
            double natural = Math.abs(target - current) / Staging.WALK_SPEED;
            double duration = Math.max(0.5, Math.min(natural, Math.max(0.5, line.duration())));
            if (walker) {
                addWalk(x, walks, start, current, target, duration);
            } else {
                x.transition(start, duration, target, Easing.EASE_IN_OUT_CUBIC);
            }
            current = target;
        }
        return new Movement(x.build(), y.build(), squash.build(), walks, fall);
    }

    /**
     * Gleichmäßiges Gehen mit Abbremsen am Ende. Die Abbremsphase dauert
     * {@link Staging#WALK_DECELERATION} Sekunden; die Geschwindigkeit ist davor konstant.
     */
    private static void addWalk(Track.Builder x, List<Walk> walks, double start, double from, double to,
                                double duration) {
        double decel = Math.min(Staging.WALK_DECELERATION, duration * 0.4);
        double cruise = duration - decel;
        double speed = Math.abs(to - from) / (cruise + decel / 2);
        double direction = Math.signum(to - from);
        x.hold(start);
        x.key(start + cruise, from + direction * speed * cruise, Easing.LINEAR);
        x.key(start + duration, to, Easing.EASE_OUT_QUAD);
        walks.add(new Walk(start, start + duration, from, to));
    }
}
