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

    /** Testbewegungen des Animations-Tests. */
    enum Motion {
        IDLE("Stehen (Idle)"), WALK("Gehen"), TALK("Sprechen"), NEUTRAL("Emotion: neutral"),
        HAPPY("Emotion: glücklich"), SURPRISED("Emotion: überrascht");

        final String label;

        Motion(String label) {
            this.label = label;
        }
    }

    static final double DURATION = 4.0;
    static final int WIDTH = 360;
    static final int HEIGHT = 640;
    private static final String ID = "figur";

    private final Stage stage;
    private final double length;

    FigurePreview(CharacterPreset preset, Motion motion, String background) {
        Emotion emotion = switch (motion) {
            case HAPPY -> Emotion.HAPPY;
            case SURPRISED -> Emotion.SURPRISED;
            default -> Emotion.NEUTRAL;
        };
        boolean walk = motion == Motion.WALK;
        boolean speak = motion != Motion.IDLE && motion != Motion.WALK;
        DialogLine line = new DialogLine(ID, "Test", emotion, walk ? Action.WALK : Action.TALK, walk ? 0.7 : null,
                null);
        Scene scene = new Scene(1, null, null, background, CameraMove.STATIC,
                List.of(new Placement(ID, walk ? 0.3 : 0.5, Entrance.NONE)), List.of(), List.of(line), 0.4, 0.4);
        Story story = new Story(Story.CURRENT_SCHEMA_VERSION, "vorschau", "Vorschau", "de", null, null,
                List.of(new CastMember(ID, preset.name(), preset.id())), List.of(scene));
        Timeline timeline = TimelineBuilder.build(story, new double[][] {{DURATION}});
        LineTiming timing = timeline.lines().get(0);
        float[] envelope = new float[(int) Math.ceil(timing.duration() * 100)];
        if (speak) {
            for (int i = 0; i < envelope.length; i++) {
                // Silben im 4-Hz-Takt mit kurzen Pausen, wie gesprochene Sprache
                double syllable = Math.max(0, Math.sin(2 * Math.PI * 4 * i / 100.0));
                double phrase = (i / 100.0) % 1.6 < 1.3 ? 1 : 0;
                envelope[i] = (float) (syllable * phrase);
            }
        }
        SpeechClip clip = new SpeechClip(0, 0, ID, timing.start(), timing.end(), envelope, 100);
        this.stage = Stage.build(timeline, Map.of(ID, Rigs.create(preset)), List.of(clip), 1);
        this.length = timeline.duration();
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
