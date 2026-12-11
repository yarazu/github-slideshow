package de.acf.animation.motion;

import de.acf.animation.easing.Easing;
import de.acf.animation.keyframe.Track;
import de.acf.core.story.DialogLine;
import de.acf.core.story.Entrance;
import de.acf.core.story.Placement;
import de.acf.core.timeline.LineTiming;
import de.acf.core.timeline.SceneTiming;
import de.acf.core.timeline.Staging;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Wege und Haltung einer Figur innerhalb einer Szene: Auftritt (Gehen, Fliegen, Fallen),
 * Gänge während Dialogzeilen (zu einer Position, zu einer anderen Figur, aufeinander zu) und
 * Sitzen. Zeiten relativ zum Szenenbeginn, Positionen in Weltkoordinaten.
 *
 * @param x      Spur der x-Position
 * @param y      Spur der y-Position (Mensch: Fußsohle, Drohne: Körpermitte)
 * @param squash Spur der Stauchung (Landung nach einem Fall)
 * @param walks  Gehabschnitte (für den Schrittzyklus)
 * @param fall   Fall-Auftritt oder {@code null}
 * @param sit    Spur des Sitzens (0 = steht, 1 = sitzt)
 * @param seats  x-Positionen der Hocker, auf denen die Figur in der Szene sitzt
 */
public record Movement(Track x, Track y, Track squash, List<Walk> walks, Fall fall, Track sit, List<Double> seats) {

    /** Schwebehöhe (Körpermitte) einer Drohne. */
    public static final double HOVER_Y = 860;
    /** Abstand zweier Figuren nach dem Aufeinander-Zugehen (etwa ein Drittel der Bildbreite). */
    public static final double MEET_GAP = 0.3 * Staging.FRAME_WIDTH;
    /** Dauer des Hinsetzens bzw. Aufstehens. */
    public static final double SIT_DURATION = 0.5;
    private static final double MIN_X = Staging.worldX(0.1);
    private static final double MAX_X = Staging.worldX(0.9);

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
        seats = List.copyOf(seats);
    }

    /** Planungszustand einer Figur. */
    private static final class Plan {
        final boolean walker;
        final Track.Builder x;
        final Track.Builder y;
        final Track.Builder squash = Track.builder(1);
        final Track.Builder sit = Track.builder(0);
        final List<Walk> walks = new ArrayList<>();
        final List<Double> seats = new ArrayList<>();
        Fall fall;
        double current;
        boolean sitting;

        Plan(boolean walker, double startX) {
            this.walker = walker;
            this.x = Track.builder(startX);
            this.y = Track.builder(walker ? Staging.GROUND_Y : HOVER_Y);
        }

        Movement build() {
            return new Movement(x.build(), y.build(), squash.build(), walks, fall, sit.build(), seats);
        }
    }

    /**
     * Plant die Wege aller Figuren einer Szene gemeinsam (nötig für Interaktionen wie
     * „zu einer Figur gehen“ und „aufeinander zugehen“).
     *
     * @param walker sagt je Figur, ob sie Beine hat (sonst schwebt sie)
     */
    public static Map<String, Movement> plan(SceneTiming timing, Predicate<String> walker) {
        Map<String, Plan> plans = new LinkedHashMap<>();
        for (Placement placement : timing.scene().characters()) {
            plans.put(placement.id(), entrance(placement, walker.test(placement.id())));
        }
        double sceneStart = timing.start();
        for (LineTiming line : timing.lines()) {
            DialogLine dialog = line.line();
            Plan plan = plans.get(dialog.speaker());
            if (plan == null) {
                continue;
            }
            double start = line.start() - sceneStart;
            double duration = line.duration();
            switch (dialog.action()) {
                case SIT -> sitDown(plan, start);
                case JUMP_UP -> standUp(plan, start, 0.3);
                case WALK -> {
                    double target = dialog.to() != null ? Staging.worldX(dialog.to())
                            : beside(plan, plans.get(dialog.toward()));
                    move(plan, start, target, duration);
                }
                case MEET -> {
                    Plan other = plans.get(dialog.toward());
                    if (other != null && Math.abs(other.current - plan.current) > MEET_GAP) {
                        double mid = (plan.current + other.current) / 2;
                        double side = Math.signum(other.current - plan.current);
                        double begin = Math.max(start, Math.max(plan.x.lastTime(), other.x.lastTime()));
                        move(plan, begin, clamp(mid - side * MEET_GAP / 2), duration);
                        move(other, begin, clamp(mid + side * MEET_GAP / 2), duration);
                    }
                }
                default -> {
                    // Sprechen und Gesten bewegen die Figur nicht von der Stelle.
                }
            }
        }
        Map<String, Movement> result = new LinkedHashMap<>();
        plans.forEach((id, plan) -> result.put(id, plan.build()));
        return result;
    }

    private static Plan entrance(Placement placement, boolean walker) {
        double home = Staging.worldX(placement.position());
        Entrance entrance = placement.entrance();
        double startX = Staging.worldX(Staging.entranceStart(entrance, placement.position()));
        Plan plan = new Plan(walker, startX);
        switch (entrance) {
            case FROM_LEFT, FROM_RIGHT -> {
                double duration = Staging.entranceDuration(entrance, placement.position());
                if (walker) {
                    addWalk(plan, 0, startX, home, duration);
                } else {
                    plan.x.key(duration, home, Easing.EASE_OUT_CUBIC);
                }
            }
            case FALL -> {
                if (walker) {
                    plan.y.key(0, -120, Easing.LINEAR);
                    plan.y.key(Staging.FALL_LANDING, Staging.GROUND_Y, Easing.EASE_IN_QUAD);
                    plan.squash.hold(Staging.FALL_LANDING)
                            .key(Staging.FALL_LANDING + 0.10, 0.80, Easing.EASE_OUT_QUAD)
                            .key(Staging.FALL_LANDING + 0.28, 1.06, Easing.EASE_OUT_QUAD)
                            .key(Staging.FALL_DURATION, 1.0, Easing.EASE_IN_OUT_SINE);
                    plan.fall = new Fall(0, Staging.FALL_LANDING, Staging.FALL_DURATION);
                } else {
                    plan.y.key(0, -300, Easing.LINEAR);
                    plan.y.key(1.0, HOVER_Y, Easing.EASE_OUT_CUBIC);
                }
            }
            case NONE -> {
                // steht bereits auf der Position
            }
        }
        plan.current = home;
        return plan;
    }

    /** Ziel neben einer anderen Figur (auf der Seite, von der man kommt). */
    private static double beside(Plan mover, Plan target) {
        if (target == null) {
            return mover.current;
        }
        double side = Math.signum(mover.current - target.current);
        if (side == 0) {
            side = -1;
        }
        double x = target.current + side * MEET_GAP;
        if (x < MIN_X || x > MAX_X) {
            x = target.current - side * MEET_GAP;
        }
        return clamp(x);
    }

    private static double clamp(double x) {
        return Math.max(MIN_X, Math.min(MAX_X, x));
    }

    private static void sitDown(Plan plan, double start) {
        if (plan.sitting) {
            return;
        }
        double begin = Math.max(start, plan.x.lastTime());
        plan.sit.transition(Math.max(begin, plan.sit.lastTime()), SIT_DURATION, 1, Easing.EASE_IN_OUT_SINE);
        plan.x.hold(begin + SIT_DURATION);
        if (plan.walker) {
            plan.seats.add(plan.current);
        }
        plan.sitting = true;
    }

    /** Aufstehen; @return Zeitpunkt, ab dem die Figur steht */
    private static double standUp(Plan plan, double start, double duration) {
        if (!plan.sitting) {
            return start;
        }
        double begin = Math.max(start, plan.sit.lastTime());
        plan.sit.transition(begin, duration, 0, Easing.EASE_OUT_QUAD);
        plan.sitting = false;
        return begin + duration;
    }

    private static void move(Plan plan, double start, double target, double lineDuration) {
        double begin = Math.max(standUp(plan, start, SIT_DURATION), plan.x.lastTime());
        if (Math.abs(target - plan.current) < 1) {
            return;
        }
        double natural = Math.abs(target - plan.current) / Staging.WALK_SPEED;
        double duration = Math.max(0.5, Math.min(natural, Math.max(0.5, lineDuration)));
        if (plan.walker) {
            addWalk(plan, begin, plan.current, target, duration);
        } else {
            plan.x.transition(begin, duration, target, Easing.EASE_IN_OUT_CUBIC);
        }
        plan.current = target;
    }

    /**
     * Gleichmäßiges Gehen mit Abbremsen am Ende. Die Abbremsphase dauert
     * {@link Staging#WALK_DECELERATION} Sekunden; die Geschwindigkeit ist davor konstant.
     */
    private static void addWalk(Plan plan, double start, double from, double to, double duration) {
        double decel = Math.min(Staging.WALK_DECELERATION, duration * 0.4);
        double cruise = duration - decel;
        double speed = Math.abs(to - from) / (cruise + decel / 2);
        double direction = Math.signum(to - from);
        plan.x.hold(start);
        plan.x.key(start + cruise, from + direction * speed * cruise, Easing.LINEAR);
        plan.x.key(start + duration, to, Easing.EASE_OUT_QUAD);
        plan.walks.add(new Walk(start, start + duration, from, to));
    }
}
