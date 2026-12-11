package de.acf.animation.motion;

import de.acf.animation.easing.Easing;
import de.acf.animation.keyframe.Track;
import de.acf.animation.pose.Channel;
import de.acf.animation.pose.Pose;
import de.acf.animation.rig.CharacterRig;
import de.acf.animation.rig.HumanRig;
import de.acf.core.story.Action;
import de.acf.core.story.DialogLine;
import de.acf.core.story.Gesture;
import de.acf.core.story.Emotion;
import de.acf.core.story.Entrance;
import de.acf.core.story.Placement;
import de.acf.core.timeline.LineTiming;
import de.acf.core.timeline.SceneTiming;
import de.acf.core.timeline.Staging;

import java.awt.Graphics2D;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

/**
 * Berechnet für jede Figur einer Szene die Pose zu jedem Zeitpunkt. Die Pose entsteht
 * aus übereinandergelegten Ebenen:
 * <ol>
 *     <li>Weg (Auftritt, Gehen, Fallen) aus {@link Movement}</li>
 *     <li>Leerlauf: Atmen, leichtes Schwanken (Drohne: Schweben)</li>
 *     <li>Gesicht: Emotion als Keyframe-Spuren mit weichen Übergängen</li>
 *     <li>Blickrichtung: Sprecher schaut zum Gesprächspartner und dann in die Kamera,
 *         Zuhörer schauen zum Sprecher</li>
 *     <li>Schrittzyklus beim Gehen, Rudern mit den Armen beim Fallen</li>
 *     <li>Gesten (additive Keyframe-Clips)</li>
 *     <li>Sprechen: Mundöffnung aus der Lautstärke (Lip-Sync), Kopf- und Handbewegung</li>
 *     <li>Nicken der Zuhörer, Blinzeln</li>
 * </ol>
 * Unveränderlich nach dem Aufbau; {@link #poseAt(double)} ist threadsicher.
 */
public final class CharacterAnimator {

    /** Ausschlag der Beine beim Gehen in Grad. */
    private static final double WALK_SWING = 16;
    /** Ausschlag der Arme beim Gehen in Grad. */
    private static final double ARM_SWING = 14;
    private static final double LOOK_AT_PARTNER = 0.85;
    private static final double TURN_TO_PARTNER = 0.45;

    private record GestureInstance(GestureClip clip, double start) {
    }

    private final String id;
    private final CharacterRig rig;
    private final boolean walker;
    private final double sceneStart;
    private final double phase;
    private final double stride;
    private final Movement movement;
    private final Map<Channel, Track> face;
    private final Map<Channel, Track> posture;
    private final Track tremble;
    private final Track lookX;
    private final Track faceTurn;
    private final List<GestureInstance> gestures;
    private final List<SpeechClip> speech;
    private final int[] beatSide;
    private final double[] nods;
    private final BlinkSchedule blinks;

    private CharacterAnimator(Placement placement, CharacterRig rig, SceneTiming timing,
                              Map<String, Movement> movements, List<SpeechClip> clips, long seed) {
        this.id = placement.id();
        this.rig = rig;
        this.walker = rig.canWalk();
        this.sceneStart = timing.start();
        this.movement = movements.get(id);
        SplittableRandom random = new SplittableRandom(seed * 1_000_003L + timing.index() * 7_919L
                + id.hashCode());
        this.phase = random.nextDouble() * 2 * Math.PI;
        this.blinks = BlinkSchedule.generate(random.nextLong(), timing.duration() + 1);
        this.stride = 2 * rig.legLength() * Math.sin(Math.toRadians(WALK_SWING)) * rig.scale();

        List<LineTiming> own = timing.lines().stream().filter(l -> l.speaker().equals(id)).toList();
        this.face = buildFace(placement, own, timing, EmotionFace.CHANNELS, EmotionFace::value);
        this.posture = buildFace(placement, own, timing, EmotionBody.CHANNELS,
                walker ? EmotionBody::value : EmotionBody::droneValue);
        this.tremble = buildTremble(placement, own, timing);

        Track.Builder look = Track.builder(0);
        Track.Builder turn = Track.builder(0);
        List<Double> nodTimes = new ArrayList<>();
        for (LineTiming line : timing.lines()) {
            double ls = line.start() - sceneStart;
            double le = line.end() - sceneStart;
            double myX = movement.x().valueAt(ls);
            if (line.speaker().equals(id)) {
                String target = line.line().lookAt();
                if (target != null && movements.containsKey(target)) {
                    // Interaktion „anschauen“: die ganze Zeile zur genannten Figur
                    double dir = Math.signum(movements.get(target).x().valueAt(ls + 0.3) - myX);
                    lookTo(look, turn, ls - 0.15, 0.3, dir == 0 ? 1 : dir);
                    continue;
                }
                double dir = partnerDirection(movements, ls, myX);
                if (dir != 0 && line.duration() > 1.2) {
                    lookTo(look, turn, ls - 0.15, 0.3, dir);
                    lookTo(look, turn, ls + 0.45 * line.duration(), 0.35, 0);
                } else {
                    lookTo(look, turn, ls - 0.15, 0.3, 0);
                }
            } else if (movements.containsKey(line.speaker())) {
                double dir = Math.signum(movements.get(line.speaker()).x().valueAt(ls) - myX);
                lookTo(look, turn, ls + 0.1, 0.3, dir);
                if (line.duration() > 1.5) {
                    nodTimes.add(le - 0.25);
                }
            }
        }
        this.lookX = look.build();
        this.faceTurn = turn.build();
        this.nods = nodTimes.stream().mapToDouble(Double::doubleValue).toArray();

        // Ebenen: Körper (Erschrecken, Aufspringen), Arme (Gesten), Kopf – jede Ebene für sich ohne Überlappung,
        // untereinander frei kombinierbar.
        List<GestureInstance> gestureList = new ArrayList<>();
        double armsFree = 0;
        double headFree = 0;
        for (LineTiming line : own) {
            DialogLine dialog = line.line();
            double ls = line.start() - sceneStart;
            double dir = targetDirection(movements, dialog, ls);
            if (dialog.action() == Action.STARTLE) {
                gestureList.add(new GestureInstance(Gestures.startle(dir, walker), Math.max(0, ls - 0.05)));
            } else if (dialog.action() == Action.JUMP_UP) {
                gestureList.add(new GestureInstance(walker ? Gestures.JUMP_UP : Gestures.DRONE_BOUNCE, ls));
            }
            var arms = Gestures.forGesture(dialog.effectiveGesture(), walker, dir);
            if (arms.isPresent()) {
                double start = Math.max(ls + 0.08, armsFree);
                gestureList.add(new GestureInstance(arms.get(), start));
                armsFree = start + arms.get().duration();
            }
            var head = Gestures.forHead(dialog.head());
            if (head.isPresent()) {
                double start = Math.max(ls + 0.1, headFree);
                gestureList.add(new GestureInstance(head.get(), start));
                headFree = start + head.get().duration();
            }
        }
        this.gestures = List.copyOf(gestureList);

        this.speech = clips.stream()
                .filter(c -> c.sceneIndex() == timing.index() && c.speaker().equals(id))
                .sorted(Comparator.comparingDouble(SpeechClip::start))
                .toList();
        this.beatSide = new int[speech.size()];
        for (int i = 0; i < speech.size(); i++) {
            SpeechClip clip = speech.get(i);
            LineTiming line = timing.lines().get(clip.lineIndex());
            if (line.line().action() != Action.TALK || line.line().effectiveGesture() != Gesture.NONE) {
                beatSide[i] = 0;
                continue;
            }
            double ls = line.start() - sceneStart;
            double dir = partnerDirection(movements, ls, movement.x().valueAt(ls));
            beatSide[i] = dir < 0 ? -1 : 1;
        }
    }

    /**
     * Erzeugt die Animatoren aller Figuren einer Szene in Zeichenreihenfolge.
     *
     * @param timing Zeitplan der Szene
     * @param rigs   Rig je Figuren-Kennung
     * @param clips  Sprach-Clips (werden nach Szene und Sprecher gefiltert)
     * @param seed   Startwert für zufällige, aber reproduzierbare Details (Blinzeln, Atemphase)
     */
    public static List<CharacterAnimator> forScene(SceneTiming timing, Map<String, CharacterRig> rigs,
                                                   List<SpeechClip> clips, long seed) {
        for (Placement placement : timing.scene().characters()) {
            if (rigs.get(placement.id()) == null) {
                throw new IllegalArgumentException("Kein Rig für Figur '" + placement.id() + "'.");
            }
        }
        Map<String, Movement> movements = Movement.plan(timing, id -> rigs.get(id).canWalk());
        List<CharacterAnimator> result = new ArrayList<>();
        for (Placement placement : timing.scene().characters()) {
            result.add(new CharacterAnimator(placement, rigs.get(placement.id()), timing, movements, clips,
                    seed));
        }
        return List.copyOf(result);
    }

    public String id() {
        return id;
    }

    public CharacterRig rig() {
        return rig;
    }

    public Movement movement() {
        return movement;
    }

    /** Beginn der Szene in Sekunden ab Videostart. */
    public double sceneStart() {
        return sceneStart;
    }

    /** Gesichtsmitte in Weltkoordinaten (ohne kleine Wackler), z. B. für den Kamerafokus. */
    public Point2D facePoint(double t) {
        double local = t - sceneStart;
        return new Point2D.Double(movement.x().valueAt(local), movement.y().valueAt(local) - rig.faceHeight());
    }

    /** Zeichnet die Figur zum Zeitpunkt {@code t} (Sekunden ab Videostart). */
    public void draw(Graphics2D g, double t) {
        rig.draw(g, poseAt(t), Staging.GROUND_Y);
    }

    /** Pose zum Zeitpunkt {@code t} in Sekunden ab Videostart. */
    public Pose poseAt(double t) {
        double local = t - sceneStart;
        Pose p = new Pose();
        p.set(Channel.X, movement.x().valueAt(local));
        p.set(Channel.Y, movement.y().valueAt(local));
        p.set(Channel.SQUASH, movement.squash().valueAt(local));
        applyIdle(p, local);
        for (Map.Entry<Channel, Track> entry : face.entrySet()) {
            p.set(entry.getKey(), entry.getValue().valueAt(local));
        }
        for (Map.Entry<Channel, Track> entry : posture.entrySet()) {
            p.add(entry.getKey(), entry.getValue().valueAt(local));
        }
        p.set(Channel.LOOK_X, lookX.valueAt(local));
        p.set(Channel.FACE_TURN, faceTurn.valueAt(local));
        if (walker) {
            applyWalk(p, local);
        } else {
            applyFlight(p, local);
        }
        applySit(p, local);
        applyFall(p, local);
        for (GestureInstance gesture : gestures) {
            gesture.clip().applyTo(p, local - gesture.start());
        }
        applySpeech(p, t);
        applyNods(p, local);
        applyTremble(p, local);
        p.set(Channel.EYE_OPEN, 1 - blinks.closedness(local));
        return p;
    }

    // ------------------------------------------------------------------ Aufbau

    /** Liefert für eine Emotion den Zielwert eines Kanals. */
    @FunctionalInterface
    private interface EmotionValues {
        double value(Emotion emotion, Channel channel);
    }

    /**
     * Keyframe-Spuren der Emotionen (Gesicht bzw. Haltung): weiche Übergänge zur Emotion jeder
     * eigenen Zeile; Überraschung entspannt sich beim Zuhören wieder.
     */
    private Map<Channel, Track> buildFace(Placement placement, List<LineTiming> own, SceneTiming timing,
                                          List<Channel> channels, EmotionValues values) {
        Emotion current;
        if (placement.entrance() == Entrance.FALL) {
            current = Emotion.SURPRISED;
        } else {
            current = own.isEmpty() ? Emotion.NEUTRAL : own.get(0).line().emotion();
        }
        Map<Channel, Track.Builder> builders = new EnumMap<>(Channel.class);
        for (Channel channel : channels) {
            builders.put(channel, Track.builder(values.value(current, channel)));
        }
        for (int i = 0; i < own.size(); i++) {
            LineTiming line = own.get(i);
            double ls = line.start() - sceneStart;
            double le = line.end() - sceneStart;
            Emotion emotion = line.line().emotion();
            if (emotion != current) {
                faceTo(builders, Math.max(0, ls - 0.12), 0.25, emotion, values);
                current = emotion;
            }
            double next = i + 1 < own.size() ? own.get(i + 1).start() - sceneStart : timing.duration();
            // Überraschung nicht ewig halten: beim Zuhören wieder entspannen.
            if (current == Emotion.SURPRISED && next - le > 1.6) {
                faceTo(builders, le + 0.5, 0.4, Emotion.NEUTRAL, values);
                current = Emotion.NEUTRAL;
            }
        }
        Map<Channel, Track> tracks = new EnumMap<>(Channel.class);
        builders.forEach((channel, builder) -> tracks.put(channel, builder.build()));
        return tracks;
    }

    private static void faceTo(Map<Channel, Track.Builder> builders, double start, double duration,
                               Emotion emotion, EmotionValues values) {
        builders.forEach((channel, builder) -> builder.transition(start, duration,
                values.value(emotion, channel), Easing.EASE_IN_OUT_SINE));
    }

    /** Stärke des Zitterns: an, solange die Figur verängstigt spricht (plus kurz danach). */
    private Track buildTremble(Placement placement, List<LineTiming> own, SceneTiming timing) {
        Track.Builder track = Track.builder(0);
        double current = 0;
        for (LineTiming line : own) {
            double target = EmotionBody.tremble(line.line().emotion());
            double ls = line.start() - sceneStart;
            if (target != current) {
                track.transition(Math.max(Math.max(0, ls - 0.1), track.lastTime()), 0.2, target,
                        Easing.EASE_IN_OUT_SINE);
                current = target;
            }
            if (current > 0) {
                track.transition(Math.max(line.end() - sceneStart + 0.6, track.lastTime()), 0.4, 0,
                        Easing.EASE_IN_OUT_SINE);
                current = 0;
            }
        }
        return track.build();
    }

    /** Richtung zum Ziel einer Zeile: Blickziel, Figur bei „toward“, sonst das nächste Gegenüber. */
    private double targetDirection(Map<String, Movement> movements, DialogLine line, double localTime) {
        double myX = movement.x().valueAt(localTime);
        for (String target : new String[] {line.lookAt(), line.toward()}) {
            if (target != null && movements.containsKey(target)) {
                double dir = Math.signum(movements.get(target).x().valueAt(localTime) - myX);
                if (dir != 0) {
                    return dir;
                }
            }
        }
        return partnerDirection(movements, localTime, myX);
    }

    private static void lookTo(Track.Builder look, Track.Builder turn, double start, double duration,
                               double direction) {
        double from = Math.max(0, start);
        look.transition(from, duration, LOOK_AT_PARTNER * direction, Easing.EASE_IN_OUT_SINE);
        turn.transition(from, duration, TURN_TO_PARTNER * direction, Easing.EASE_IN_OUT_SINE);
    }

    /** Richtung (-1, 0, 1) zur nächstgelegenen anderen Figur der Szene. */
    private double partnerDirection(Map<String, Movement> movements, double localTime, double myX) {
        double best = Double.MAX_VALUE;
        double direction = 0;
        for (Map.Entry<String, Movement> entry : movements.entrySet()) {
            if (entry.getKey().equals(id)) {
                continue;
            }
            double dx = entry.getValue().x().valueAt(localTime) - myX;
            if (Math.abs(dx) < best) {
                best = Math.abs(dx);
                direction = Math.signum(dx);
            }
        }
        return direction;
    }

    // ------------------------------------------------------------------ Ebenen

    private void applyIdle(Pose p, double t) {
        double breath = Math.sin(2 * Math.PI * t / 3.4 + phase);
        if (walker) {
            p.set(Channel.BREATH, 1 + 0.012 * breath);
            p.add(Channel.SHOULDER_L, 1.5 * breath);
            p.add(Channel.SHOULDER_R, 1.5 * breath);
            p.add(Channel.HEAD_TILT, 1.8 * Math.sin(2 * Math.PI * t / 5.7 + phase * 1.3));
            p.add(Channel.BODY_LEAN, 0.8 * Math.sin(2 * Math.PI * t / 6.3 + phase * 0.7));
        } else {
            p.add(Channel.LIFT, 12 * Math.sin(2 * Math.PI * t / 2.3 + phase));
            p.add(Channel.HEAD_TILT, 4 * Math.sin(2 * Math.PI * t / 3.1 + phase * 1.7));
        }
    }

    /**
     * Schrittzyklus: Die Phase folgt der zurückgelegten Strecke, damit die Füße nicht rutschen.
     * Beinwinkel-Vorzeichen hängen von der Bildseite ab (links: positiv = nach links).
     */
    private void applyWalk(Pose p, double local) {
        for (Movement.Walk walk : movement.walks()) {
            if (local < walk.start() || local > walk.end() + 0.25) {
                continue;
            }
            double weight = Easing.smoothstep(walk.start(), walk.start() + 0.15, local)
                    * (1 - Easing.smoothstep(walk.end() - 0.1, walk.end() + 0.25, local));
            if (weight <= 0) {
                continue;
            }
            double x = movement.x().valueAt(Math.min(local, walk.end()));
            double phi = Math.abs(x - walk.fromX()) / stride * Math.PI;
            double s = Math.sin(phi);
            double c = Math.cos(phi);
            double dir = walk.direction();
            double swing = WALK_SWING * s * weight;
            p.add(Channel.HIP_L, -dir * swing);
            p.add(Channel.HIP_R, -dir * swing);
            double liftL = Math.max(0, c) * weight;
            double liftR = Math.max(0, -c) * weight;
            p.add(Channel.LIFT_L, 0.55 * liftL);
            p.add(Channel.LIFT_R, 0.55 * liftR);
            p.add(Channel.KNEE_L, dir * 28 * liftL);
            p.add(Channel.KNEE_R, -dir * 28 * liftR);
            // Körper senkt sich, wenn die Beine gespreizt sind, damit das Standbein den Boden berührt.
            p.add(Channel.LIFT, rig.legLength() * (1 - Math.cos(Math.toRadians(WALK_SWING * Math.abs(s))))
                    * weight);
            double arm = ARM_SWING * s * weight;
            p.add(Channel.SHOULDER_L, -dir * -arm);
            p.add(Channel.SHOULDER_R, -dir * -arm);
            p.add(Channel.ELBOW_L, 10 * weight);
            p.add(Channel.ELBOW_R, 10 * weight);
            p.add(Channel.BODY_LEAN, 4 * dir * weight);
            p.blend(Channel.LOOK_X, 0.7 * dir, weight);
            p.blend(Channel.FACE_TURN, 0.55 * dir, weight);
        }
    }

    /** Sitzen: Oberschenkel zur Kamera (verkürzt), Körper sinkt auf den Hocker, Hände auf den Knien. */
    private void applySit(Pose p, double local) {
        double s = movement.sit().valueAt(local);
        if (s <= 0) {
            return;
        }
        if (walker) {
            p.add(Channel.LIFT_L, HumanRig.SIT_LIFT * s);
            p.add(Channel.LIFT_R, HumanRig.SIT_LIFT * s);
            p.add(Channel.LIFT, rig.thighLength() * 0.42 * HumanRig.SIT_LIFT * s);
            p.add(Channel.HIP_L, 13 * s);
            p.add(Channel.HIP_R, 13 * s);
            p.add(Channel.KNEE_L, -13 * s);
            p.add(Channel.KNEE_R, -13 * s);
            p.add(Channel.ELBOW_L, 28 * s);
            p.add(Channel.ELBOW_R, 28 * s);
            p.add(Channel.SHOULDER_L, -3 * s);
            p.add(Channel.SHOULDER_R, -3 * s);
        } else {
            p.add(Channel.LIFT, 150 * s);
        }
    }

    private void applyTremble(Pose p, double local) {
        double w = tremble.valueAt(local);
        if (w <= 0) {
            return;
        }
        p.add(Channel.X, 3.5 * w * Math.sin(2 * Math.PI * 12 * local));
        p.add(Channel.HEAD_TILT, 1.4 * w * Math.sin(2 * Math.PI * 9 * local + 0.7));
    }

    private void applyFlight(Pose p, double local) {
        double dt = 1.0 / 60;
        double vx = (movement.x().valueAt(local + dt) - movement.x().valueAt(local - dt)) / (2 * dt);
        p.add(Channel.HEAD_TILT, Math.max(-16, Math.min(16, vx * 0.035)));
        if (Math.abs(vx) > 1) {
            double weight = Math.min(1, Math.abs(vx) / 200);
            p.blend(Channel.LOOK_X, Math.signum(vx) * 0.8, weight);
            p.blend(Channel.FACE_TURN, Math.signum(vx) * 0.6, weight);
        }
    }

    private void applyFall(Pose p, double local) {
        Movement.Fall fall = movement.fall();
        if (fall == null || local > fall.landing() + 0.4) {
            return;
        }
        double weight = 1 - Easing.smoothstep(fall.landing(), fall.landing() + 0.35, local);
        if (weight <= 0) {
            return;
        }
        double flail = Math.sin(2 * Math.PI * 4.5 * local);
        p.blend(Channel.SHOULDER_L, 150 + 22 * flail, weight);
        p.blend(Channel.SHOULDER_R, 150 - 22 * flail, weight);
        p.blend(Channel.ELBOW_L, -20 + 25 * flail, weight);
        p.blend(Channel.ELBOW_R, -20 - 25 * flail, weight);
        p.blend(Channel.HIP_L, 18 + 10 * flail, weight);
        p.blend(Channel.HIP_R, 18 - 10 * flail, weight);
        p.blend(Channel.KNEE_L, -35, weight);
        p.blend(Channel.KNEE_R, -35, weight);
        p.blend(Channel.EYE_WIDE, 1, weight);
        p.blend(Channel.MOUTH_ROUND, 1, weight);
        p.blend(Channel.MOUTH_OPEN, 0.8, weight);
        p.blend(Channel.BROW_RAISE, 1, weight);
    }

    private void applySpeech(Pose p, double t) {
        for (int i = 0; i < speech.size(); i++) {
            SpeechClip clip = speech.get(i);
            if (t < clip.start() - 0.15 || t > clip.end() + 0.2) {
                continue;
            }
            double weight = Easing.smoothstep(clip.start() - 0.12, clip.start() + 0.05, t)
                    * (1 - Easing.smoothstep(clip.end() - 0.05, clip.end() + 0.18, t));
            double level = clip.level(t);
            double slow = clip.slowLevel(t);
            double mouth = Math.pow(clamp01((level - 0.12) / 0.68), 0.8);
            double base = p.get(Channel.MOUTH_OPEN) * (1 - weight);
            p.set(Channel.MOUTH_OPEN, Math.max(base, mouth));
            double sway = Math.sin(2 * Math.PI * (t - clip.start()) / 1.7);
            if (walker) {
                p.add(Channel.HEAD_BOB, -6 * slow * weight);
                p.add(Channel.HEAD_TILT, 2.4 * sway * weight);
                if (beatSide[i] < 0) {
                    p.add(Channel.ELBOW_L, 30 * slow * weight);
                    p.add(Channel.SHOULDER_L, 9 * slow * weight);
                } else if (beatSide[i] > 0) {
                    p.add(Channel.ELBOW_R, 30 * slow * weight);
                    p.add(Channel.SHOULDER_R, 9 * slow * weight);
                }
            } else {
                p.add(Channel.LIFT, -5 * slow * weight);
                p.add(Channel.HEAD_TILT, 3 * sway * weight);
            }
        }
    }

    private void applyNods(Pose p, double local) {
        for (double start : nods) {
            double u = (local - start) / 0.5;
            if (u <= 0 || u >= 1) {
                continue;
            }
            double bump = Math.sin(Math.PI * u);
            if (walker) {
                p.add(Channel.HEAD_BOB, 6 * bump);
                p.add(Channel.HEAD_TILT, 1.5 * bump);
            } else {
                p.add(Channel.LIFT, 6 * bump);
            }
        }
    }

    private static double clamp01(double v) {
        return Math.max(0, Math.min(1, v));
    }
}
