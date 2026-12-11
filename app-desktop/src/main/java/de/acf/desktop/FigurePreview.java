package de.acf.desktop;

import de.acf.animation.draw.Draw;
import de.acf.animation.motion.SpeechClip;
import de.acf.animation.rig.Rigs;
import de.acf.animation.scene.Stage;
import de.acf.core.character.CharacterPreset;
import de.acf.core.story.Action;
import de.acf.core.story.CameraMove;
import de.acf.core.story.CastMember;
import de.acf.core.story.DialogLine;
import de.acf.core.story.Emotion;
import de.acf.core.story.Gesture;
import de.acf.core.story.HeadMove;
import de.acf.core.story.Transition;
import de.acf.core.story.Entrance;
import de.acf.core.story.Placement;
import de.acf.core.story.Scene;
import de.acf.core.story.Story;
import de.acf.core.timeline.LineTiming;
import de.acf.core.timeline.Timeline;
import de.acf.core.timeline.TimelineBuilder;
import de.acf.core.timeline.Staging;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Map;

/**
 * Vorschau einer Figur mit der echten Animations-Engine: eine Mini-Szene mit genau einer
 * Figur, die eine Testbewegung ausführt (Stehen, Gehen, Sprechen, Emotion). Die Mundbewegung
 * beim Sprechen folgt einem gleichmäßigen Testsignal (ohne Ton). Zeichnen dauert einige
 * Millisekunden; nicht im UI-Thread aufrufen.
 */
final class FigurePreview {

    /** Testbewegungen des Animations-Tests (alle Emotionen und Bewegungen der Engine). */
    enum Motion {
        IDLE("Stehen (Idle)"), WALK("Gehen"), TALK("Sprechen"), SIT("Sitzen"), JUMP_UP("Aufspringen"),
        HEAD_TURN("Kopfdrehen"), POINT("Zeigen"), WAVE("Winken"), STARTLE("Erschrecken"),
        NEUTRAL("neutral"), HAPPY("glücklich"), SAD("traurig"), ANGRY("wütend"), SURPRISED("überrascht"),
        SCARED("verängstigt"), CONFUSED("verwirrt");

        final String label;

        Motion(String label) {
            this.label = label;
        }

        boolean emotion() {
            return ordinal() >= NEUTRAL.ordinal();
        }

        /** Zeitpunkt für das Standbild, an dem die Bewegung gut zu sehen ist. */
        double stillTime() {
            return switch (this) {
                case WALK -> 2.0;
                case SIT -> 2.6;
                case JUMP_UP -> 3.7;
                case STARTLE -> 0.75;
                case POINT, HEAD_TURN -> 1.0;
                case WAVE -> 1.1;
                default -> 1.4;
            };
        }
    }

    static final double DURATION = 4.0;
    static final int WIDTH = 360;
    static final int HEIGHT = 640;
    private static final String ID = "figur";

    private final Stage stage;
    private final double length;

    FigurePreview(CharacterPreset preset, Motion motion, String background) {
        List<DialogLine> lines = lines(motion);
        Scene scene = new Scene(1, null, null, background, CameraMove.STATIC,
                List.of(new Placement(ID, motion == Motion.WALK ? 0.3 : 0.5, Entrance.NONE)), List.of(), lines, 0.4,
                0.4, Transition.CUT, null, null);
        Story story = new Story(Story.CURRENT_SCHEMA_VERSION, "vorschau", "Vorschau", "de", null, null,
                List.of(new CastMember(ID, preset.name(), preset.id())), List.of(scene));
        double[][] durations = {new double[lines.size()]};
        java.util.Arrays.fill(durations[0], DURATION / lines.size() + (lines.size() > 1 ? 0.6 : 0));
        Timeline timeline = TimelineBuilder.build(story, durations);
        boolean speak = motion == Motion.TALK || motion.emotion();
        List<SpeechClip> clips = new java.util.ArrayList<>();
        for (LineTiming timing : timeline.lines()) {
            float[] envelope = new float[(int) Math.ceil(timing.duration() * 100)];
            if (speak) {
                for (int i = 0; i < envelope.length; i++) {
                    // Silben im 4-Hz-Takt mit kurzen Pausen, wie gesprochene Sprache
                    double syllable = Math.max(0, Math.sin(2 * Math.PI * 4 * i / 100.0));
                    double phrase = (i / 100.0) % 1.6 < 1.3 ? 1 : 0;
                    envelope[i] = (float) (syllable * phrase);
                }
            }
            clips.add(new SpeechClip(0, timing.lineIndex(), ID, timing.start(), timing.end(), envelope, 100));
        }
        this.stage = Stage.build(timeline, Map.of(ID, Rigs.create(preset)), clips, 1);
        this.length = timeline.duration();
    }

    private static DialogLine line(Emotion emotion, Action action, Double to, Gesture gesture, HeadMove head) {
        return new DialogLine(ID, "Test", emotion, action, to, null, gesture, head, null, null);
    }

    private static List<DialogLine> lines(Motion motion) {
        Gesture none = Gesture.NONE;
        HeadMove still = HeadMove.NONE;
        return switch (motion) {
            case IDLE, TALK -> List.of(line(Emotion.NEUTRAL, Action.TALK, null, none, still));
            case WALK -> List.of(line(Emotion.NEUTRAL, Action.WALK, 0.7, none, still));
            case SIT -> List.of(line(Emotion.NEUTRAL, Action.SIT, null, none, still));
            case JUMP_UP -> List.of(line(Emotion.NEUTRAL, Action.SIT, null, none, still),
                    line(Emotion.HAPPY, Action.JUMP_UP, null, none, still));
            case HEAD_TURN -> List.of(line(Emotion.NEUTRAL, Action.TALK, null, none, HeadMove.TURN));
            case POINT -> List.of(line(Emotion.NEUTRAL, Action.TALK, null, Gesture.POINT, still));
            case WAVE -> List.of(line(Emotion.HAPPY, Action.TALK, null, Gesture.WAVE, still));
            case STARTLE -> List.of(line(Emotion.SCARED, Action.STARTLE, null, none, still));
            default -> List.of(line(Emotion.valueOf(motion.name()), Action.TALK, null, none, still));
        };
    }

    /** Dauer einer Wiederholung in Sekunden. */
    double length() {
        return length;
    }

    /** Bild zum Zeitpunkt {@code t} (Sekunden, wird wiederholt) in Vorschaugröße. */
    BufferedImage render(double t) {
        BufferedImage image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g = image.createGraphics();
        try {
            Draw.quality(g);
            g.scale(WIDTH / Staging.FRAME_WIDTH, HEIGHT / Staging.FRAME_HEIGHT);
            stage.render(g, t % length);
        } finally {
            g.dispose();
        }
        return image;
    }
}
