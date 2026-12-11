package de.acf.animation;

import de.acf.animation.draw.Draw;
import de.acf.animation.motion.CharacterAnimator;
import de.acf.animation.pose.Channel;
import de.acf.animation.pose.Pose;
import de.acf.animation.scene.Stage;
import de.acf.core.timeline.Timeline;
import org.junit.jupiter.api.Test;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

import static org.assertj.core.api.Assertions.assertThat;

/** Dieselbe Figur sieht in jeder Szene gleich aus: gleiche Pose ergibt pixelgleiche Bilder. */
class FigureConsistencyTest {

    private static int[] draw(CharacterAnimator animator, Pose pose) {
        BufferedImage image = new BufferedImage(900, 1400, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        try {
            Draw.quality(g);
            animator.rig().draw(g, pose.copy().set(Channel.X, 450).set(Channel.Y, 1300), 1300);
        } finally {
            g.dispose();
        }
        return image.getRGB(0, 0, 900, 1400, null, 0, 900);
    }

    @Test
    void sameFigureWithSamePoseIsPixelIdenticalInTwoScenes() {
        Timeline timeline = TestScenes.timeline();
        Stage stage = Stage.build(timeline, TestScenes.rigs(), TestScenes.clips(timeline), 1);
        double inScene1 = timeline.scenes().get(0).end() - 0.2;
        double inScene2 = timeline.scenes().get(1).end() - 0.2;
        CharacterAnimator max1 = stage.charactersAt(inScene1).stream().filter(a -> a.id().equals("max")).findFirst()
                .orElseThrow();
        CharacterAnimator max2 = stage.charactersAt(inScene2).stream().filter(a -> a.id().equals("max")).findFirst()
                .orElseThrow();
        assertThat(max1).isNotSameAs(max2);
        // Pose aus Szene 1 in beiden Szenen zeichnen (Hintergrund und Kamera spielen dabei keine Rolle)
        Pose pose = max1.poseAt(inScene1);
        assertThat(draw(max2, pose)).isEqualTo(draw(max1, pose));
        // Unterschiedliche Posen ergeben auch unterschiedliche Bilder (der Vergleich ist aussagekräftig)
        assertThat(draw(max2, max2.poseAt(inScene2))).isNotEqualTo(draw(max1, pose));
    }
}
