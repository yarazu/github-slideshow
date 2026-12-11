package de.acf.animation;

import de.acf.animation.draw.Draw;
import de.acf.animation.rig.CharacterRig;
import de.acf.animation.rig.Rigs;
import de.acf.animation.scene.Stage;
import de.acf.animation.style.StyleProfile;
import de.acf.core.character.CharacterPresets;
import de.acf.core.json.StoryJson;
import de.acf.core.story.AnimationStyle;
import de.acf.core.story.Story;
import de.acf.core.story.Transition;
import de.acf.core.timeline.Timeline;
import de.acf.core.timeline.TimelineBuilder;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Drei Stile und vier Übergänge: Bilder unterscheiden sich, Galerie unter build/galerie. */
class StyleAndTransitionTest {

    static final String STORY = """
            {"schemaVersion": 1, "title": "Übergänge", "language": "de",
             "characters": [{"id": "max", "name": "Max", "preset": "max"}],
             "scenes": [
               {"number": 1, "background": "wohnzimmer", "camera": "static", "characters": [{"id": "max", "position": 0.5}],
                "lines": [{"speaker": "max", "text": "eins"}]},
               {"number": 2, "background": "park", "camera": "static", "transition": "cut",
                "characters": [{"id": "max", "position": 0.5}], "lines": [{"speaker": "max", "text": "zwei"}]},
               {"number": 3, "background": "strand", "camera": "static", "transition": "fade",
                "characters": [{"id": "max", "position": 0.5}], "lines": [{"speaker": "max", "text": "drei"}]},
               {"number": 4, "background": "kueche", "camera": "static", "transition": "wipe",
                "characters": [{"id": "max", "position": 0.5}], "lines": [{"speaker": "max", "text": "vier"}]},
               {"number": 5, "background": "buero", "camera": "static", "transition": "zoom", "time": "night",
                "characters": [{"id": "max", "position": 0.5}], "lines": [{"speaker": "max", "text": "fünf"}]}
             ]}
            """;

    static BufferedImage frame(Stage stage, double t) {
        BufferedImage image = new BufferedImage(1080, 1920, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        Draw.quality(g);
        stage.render(g, t);
        g.dispose();
        return image;
    }

    static int[] pixels(BufferedImage image) {
        return image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
    }

    static Stage stage(AnimationStyle style) {
        Story story = StoryJson.parse(STORY);
        Timeline timeline = TimelineBuilder.build(story, new double[][] {{2}, {2}, {2}, {2}, {2}});
        StyleProfile profile = StyleProfile.of(style);
        Map<String, CharacterRig> rigs = new LinkedHashMap<>();
        rigs.put("max", Rigs.create(CharacterPresets.builtIn("max"), profile));
        return Stage.build(timeline, rigs, TestScenes.clips(timeline), 1, profile);
    }

    @Test
    void threeStylesLookDifferent() throws Exception {
        BufferedImage sheet = new BufferedImage(3 * 540, 960, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = sheet.createGraphics();
        int[] previous = null;
        int col = 0;
        for (AnimationStyle style : AnimationStyle.values()) {
            BufferedImage image = frame(stage(style), 1.2);
            int[] px = pixels(image);
            if (previous != null) {
                assertThat(px).as(style.name()).isNotEqualTo(previous);
            }
            previous = px;
            g.drawImage(image, col++ * 540, 0, 540, 960, null);
        }
        g.dispose();
        Files.createDirectories(Path.of("build/galerie"));
        ImageIO.write(sheet, "png", Path.of("build/galerie/stile.png").toFile());
    }

    @Test
    void transitionsBlendBothScenesAroundTheCut() throws Exception {
        Stage stage = stage(AnimationStyle.MODERN);
        Timeline timeline = stage.timeline();
        assertThat(stage.transitionInto(2)).isEqualTo(Transition.FADE);
        assertThat(stage.transitionInto(3)).isEqualTo(Transition.WIPE);
        assertThat(stage.transitionInto(4)).isEqualTo(Transition.ZOOM);
        BufferedImage sheet = new BufferedImage(4 * 360, 3 * 640, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = sheet.createGraphics();
        for (int into = 1; into <= 4; into++) {
            double cut = timeline.scenes().get(into).start();
            int[] before = pixels(frame(stage, cut - 0.5));
            int[] after = pixels(frame(stage, cut + 0.5));
            BufferedImage middle = frame(stage, cut);
            int[] mid = pixels(middle);
            if (into == 1) {
                // Schnitt: kurz vor dem Wechsel kaum Änderung, beim Wechsel ein harter Sprung
                double calm = diff(pixels(frame(stage, cut - 0.03)), pixels(frame(stage, cut - 0.01)));
                double jump = diff(pixels(frame(stage, cut - 0.01)), pixels(frame(stage, cut + 0.01)));
                assertThat(jump).as("Schnitt").isGreaterThan(10 * calm + 5);
            } else {
                assertThat(mid).as("Übergang " + into).isNotEqualTo(before).isNotEqualTo(after);
                assertThat(mean(middle)).as("kein Schwarzbild").isGreaterThan(40);
            }
            for (int k = 0; k < 3; k++) {
                g.drawImage(frame(stage, cut - 0.25 + k * 0.25), (into - 1) * 360, k * 640, 360, 640, null);
            }
        }
        g.dispose();
        Files.createDirectories(Path.of("build/galerie"));
        ImageIO.write(sheet, "png", Path.of("build/galerie/uebergaenge.png").toFile());
    }

    static double diff(int[] a, int[] b) {
        long sum = 0;
        for (int i = 0; i < a.length; i++) {
            sum += Math.abs(((a[i] >> 8) & 255) - ((b[i] >> 8) & 255));
        }
        return sum / (double) a.length;
    }

    static double mean(BufferedImage image) {
        long sum = 0;
        int[] px = pixels(image);
        for (int p : px) {
            sum += ((p >> 16) & 255) + ((p >> 8) & 255) + (p & 255);
        }
        return sum / (3.0 * px.length);
    }
}
