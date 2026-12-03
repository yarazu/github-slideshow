package de.acf.animation;

import de.acf.animation.motion.SpeechClip;
import de.acf.animation.rig.CharacterRig;
import de.acf.animation.rig.Rigs;
import de.acf.core.character.CharacterPresets;
import de.acf.core.json.StoryJson;
import de.acf.core.story.Story;
import de.acf.core.timeline.LineTiming;
import de.acf.core.timeline.Timeline;
import de.acf.core.timeline.TimelineBuilder;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Kleine Test-Geschichte mit Auftritten, Portal und künstlichen Lautstärkekurven. */
final class TestScenes {

    static final String STORY = """
            {
              "schemaVersion": 1, "title": "Test", "language": "de",
              "characters": [ {"id": "max", "name": "Max", "preset": "max"},
                              {"id": "nova", "name": "NOVA", "preset": "nova"} ],
              "scenes": [
                { "number": 1, "background": "wohnzimmer", "camera": "push-in",
                  "characters": [ {"id": "max", "position": 0.4, "entrance": "from-left"} ],
                  "props": [ {"type": "portal"} ],
                  "lines": [ {"speaker": "max", "text": "Hallo!", "emotion": "happy", "action": "gesture"},
                             {"speaker": "max", "text": "Was ist das?", "emotion": "surprised", "action": "walk", "to": 0.6} ] },
                { "number": 2, "background": "zukunftsstadt",
                  "characters": [ {"id": "max", "position": 0.35, "entrance": "fall"},
                                  {"id": "nova", "position": 0.7, "entrance": "from-right"} ],
                  "lines": [ {"speaker": "nova", "text": "Willkommen.", "emotion": "happy"},
                             {"speaker": "max", "text": "Danke.", "emotion": "neutral"} ] }
              ]
            }
            """;

    static final double[][] DURATIONS = {{1.5, 2.0}, {1.2, 1.0}};

    private TestScenes() {
    }

    static Story story() {
        return StoryJson.parse(STORY);
    }

    static Timeline timeline() {
        return TimelineBuilder.build(story(), DURATIONS);
    }

    static Map<String, CharacterRig> rigs() {
        Map<String, CharacterRig> rigs = new LinkedHashMap<>();
        rigs.put("max", Rigs.create(CharacterPresets.builtIn("max")));
        rigs.put("nova", Rigs.create(CharacterPresets.builtIn("nova")));
        return rigs;
    }

    /** Sprachclips mit gleichmäßig schwankender Lautstärke (Silben im 5-Hz-Takt). */
    static List<SpeechClip> clips(Timeline timeline) {
        List<SpeechClip> clips = new ArrayList<>();
        double rate = 100;
        for (LineTiming line : timeline.lines()) {
            float[] envelope = new float[(int) Math.ceil(line.duration() * rate)];
            for (int i = 0; i < envelope.length; i++) {
                envelope[i] = (float) (0.5 + 0.5 * Math.sin(2 * Math.PI * 5 * i / rate));
            }
            clips.add(new SpeechClip(line.sceneIndex(), line.lineIndex(), line.speaker(), line.start(),
                    line.end(), envelope, rate));
        }
        return clips;
    }

    static BufferedImage canvas() {
        return new BufferedImage(1080, 1920, BufferedImage.TYPE_INT_RGB);
    }

    static Graphics2D graphics(BufferedImage image) {
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        return g;
    }

    static int[] pixels(BufferedImage image) {
        return image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
    }

    static long differingPixels(BufferedImage a, BufferedImage b) {
        int[] pa = pixels(a);
        int[] pb = pixels(b);
        long count = 0;
        for (int i = 0; i < pa.length; i++) {
            if (pa[i] != pb[i]) {
                count++;
            }
        }
        return count;
    }

    static long distinctColors(BufferedImage image) {
        return Arrays.stream(pixels(image)).distinct().count();
    }
}
