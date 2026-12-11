package de.acf.animation;

import de.acf.animation.draw.Draw;
import de.acf.animation.motion.CharacterAnimator;
import de.acf.animation.pose.Channel;
import de.acf.animation.pose.Pose;
import de.acf.animation.scene.Stage;
import de.acf.core.json.StoryJson;
import de.acf.core.story.Story;
import de.acf.core.timeline.LineTiming;
import de.acf.core.timeline.Timeline;
import de.acf.core.timeline.TimelineBuilder;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Alle Emotionen und Bewegungen aus Meilenstein 6: Posen werden geprüft und als Galerie gespeichert. */
class MotionGalleryTest {

    static final String STORY = """
            {"schemaVersion": 1, "title": "Galerie", "language": "de",
             "characters": [{"id": "max", "name": "Max", "preset": "max"}, {"id": "nova", "name": "NOVA", "preset": "nova"}],
             "scenes": [{"number": 1, "background": "wohnzimmer", "camera": "static",
               "characters": [{"id": "max", "position": 0.35}, {"id": "nova", "position": 0.75}],
               "lines": [
                 {"speaker": "max", "text": "neutral", "emotion": "neutral", "gesture": "none", "head": "none"},
                 {"speaker": "max", "text": "glücklich", "emotion": "happy", "gesture": "none", "head": "none"},
                 {"speaker": "max", "text": "traurig", "emotion": "sad", "gesture": "none", "head": "none"},
                 {"speaker": "max", "text": "wütend", "emotion": "angry", "gesture": "none", "head": "none"},
                 {"speaker": "max", "text": "überrascht", "emotion": "surprised", "gesture": "none", "head": "none"},
                 {"speaker": "max", "text": "verängstigt", "emotion": "scared", "gesture": "none", "head": "none"},
                 {"speaker": "max", "text": "verwirrt", "emotion": "confused", "gesture": "none", "head": "none"},
                 {"speaker": "max", "text": "zeigen", "gesture": "point", "lookAt": "nova", "head": "none"},
                 {"speaker": "max", "text": "winken", "gesture": "wave", "head": "none"},
                 {"speaker": "max", "text": "Kopfdrehen", "gesture": "none", "head": "turn"},
                 {"speaker": "max", "text": "erschrecken", "action": "startle", "emotion": "scared", "gesture": "none", "head": "none"},
                 {"speaker": "max", "text": "sitzen", "action": "sit", "gesture": "none", "head": "none"},
                 {"speaker": "max", "text": "sitzen und winken", "gesture": "wave", "head": "none"},
                 {"speaker": "max", "text": "aufspringen", "action": "jump-up", "gesture": "none", "head": "none"},
                 {"speaker": "max", "text": "aufeinander zu", "action": "meet", "toward": "nova", "gesture": "none", "head": "none"}
               ]}]}
            """;
    /** Zeitpunkt innerhalb jeder Zeile (Anteil), an dem die Pose am deutlichsten ist. */
    static final double[] AT = {0.6, 0.6, 0.6, 0.6, 0.6, 0.6, 0.6, 0.45, 0.5, 0.25, 0.12, 0.9, 0.6, 0.18, 0.95};

    @Test
    void everyEmotionAndMovementChangesThePoseAndRenders() throws Exception {
        Story story = StoryJson.parse(STORY);
        double[][] durations = {new double[story.scenes().get(0).lines().size()]};
        java.util.Arrays.fill(durations[0], 2.4);
        Timeline timeline = TimelineBuilder.build(story, durations);
        Stage stage = Stage.build(timeline, TestScenes.rigs(), TestScenes.clips(timeline), 1);

        List<LineTiming> lines = timeline.lines();
        int cols = 5;
        int cellW = 540;
        int cellH = 960;
        BufferedImage sheet = new BufferedImage(cols * cellW, ((lines.size() + cols - 1) / cols) * cellH,
                BufferedImage.TYPE_INT_RGB);
        Graphics2D out = sheet.createGraphics();
        List<Pose> poses = new ArrayList<>();
        for (int i = 0; i < lines.size(); i++) {
            LineTiming line = lines.get(i);
            double t = line.start() + AT[i] * line.duration();
            CharacterAnimator max = stage.charactersAt(t).get(0);
            poses.add(max.poseAt(t));
            BufferedImage frame = new BufferedImage(1080, 1920, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = frame.createGraphics();
            Draw.quality(g);
            stage.render(g, t);
            g.dispose();
            out.drawImage(frame, (i % cols) * cellW, (i / cols) * cellH, cellW, cellH, null);
            out.setColor(Color.BLACK);
            out.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 34));
            out.drawString(line.line().text(), (i % cols) * cellW + 16, (i / cols) * cellH + 46);
        }
        out.dispose();
        Path dir = Path.of("build/galerie");
        Files.createDirectories(dir);
        ImageIO.write(sheet, "png", dir.resolve("bewegungen.png").toFile());

        // Jede Emotion sieht anders aus als neutral
        for (int i = 1; i <= 6; i++) {
            assertThat(poses.get(i)).as(lines.get(i).line().text()).isNotEqualTo(poses.get(0));
        }
        assertThat(poses.get(2).get(Channel.SMILE)).isNegative();
        assertThat(poses.get(3).get(Channel.BROW_TILT)).isGreaterThan(0.5);
        assertThat(poses.get(6).get(Channel.BROW_ASYM)).isGreaterThan(0.5);
        assertThat(poses.get(7).get(Channel.SHOULDER_R)).as("zeigt nach rechts zu NOVA").isGreaterThan(60);
        assertThat(poses.get(8).get(Channel.SHOULDER_R) + poses.get(8).get(Channel.SHOULDER_L))
                .as("winkt").isGreaterThan(110);
        assertThat(Math.abs(poses.get(9).get(Channel.LOOK_X))).as("Kopf gedreht").isGreaterThan(0.7);
        assertThat(poses.get(10).get(Channel.SHOULDER_L)).as("Arme hoch beim Erschrecken").isGreaterThan(90);
        assertThat(poses.get(11).get(Channel.LIFT_L)).as("sitzt").isGreaterThan(1.5);
        assertThat(poses.get(12).get(Channel.LIFT_L)).as("sitzt noch beim Winken").isGreaterThan(1.5);
        assertThat(poses.get(12).get(Channel.SHOULDER_R) + poses.get(12).get(Channel.SHOULDER_L)).isGreaterThan(110);
        assertThat(poses.get(14).get(Channel.LIFT_L)).as("steht nach dem Aufspringen").isLessThan(0.3);
        // Aufeinander zugehen: beide stehen am Ende etwa MEET_GAP auseinander
        double end = lines.get(14).end();
        List<CharacterAnimator> both = stage.charactersAt(end);
        double distance = Math.abs(both.get(0).poseAt(end).get(Channel.X) - both.get(1).poseAt(end).get(Channel.X));
        assertThat(distance).isBetween(300.0, 350.0);
    }
}
