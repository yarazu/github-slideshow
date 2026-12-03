package de.acf.animation;

import de.acf.animation.scene.Backgrounds;
import de.acf.animation.scene.Stage;
import de.acf.core.AcfException;
import de.acf.core.json.StoryJson;
import de.acf.core.story.Story;
import de.acf.core.timeline.Staging;
import de.acf.core.timeline.Timeline;
import org.junit.jupiter.api.Test;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StageTest {

    @Test
    void checkReportsUnknownBackgroundsAndProps() {
        Story story = StoryJson.parse(TestScenes.STORY
                .replace("\"zukunftsstadt\"", "\"mondbasis\"")
                .replace("\"type\": \"portal\"", "\"type\": \"rakete\""));
        assertThat(Stage.check(story))
                .anyMatch(m -> m.contains("mondbasis"))
                .anyMatch(m -> m.contains("rakete"));
        assertThat(Stage.check(TestScenes.story())).isEmpty();
    }

    @Test
    void unknownBackgroundHasHelpfulMessage() {
        assertThatThrownBy(() -> Backgrounds.create("mondbasis"))
                .isInstanceOf(AcfException.class)
                .hasMessageContaining("wohnzimmer");
    }

    @Test
    void everyBackgroundIsPaintedAndAnimated() {
        for (String id : Backgrounds.IDS) {
            var background = Backgrounds.create(id);
            // Die Welt ist breiter als das Bild (Kameraschwenks), daher hier in voller Weltbreite zeichnen.
            BufferedImage first = new BufferedImage((int) Staging.WORLD_WIDTH, 1920, BufferedImage.TYPE_INT_RGB);
            BufferedImage later = new BufferedImage((int) Staging.WORLD_WIDTH, 1920, BufferedImage.TYPE_INT_RGB);
            Graphics2D g1 = TestScenes.graphics(first);
            Graphics2D g2 = TestScenes.graphics(later);
            background.paintStatic(g1);
            background.paintAnimated(g1, 0);
            background.paintStatic(g2);
            background.paintAnimated(g2, 1.7);
            g1.dispose();
            g2.dispose();
            assertThat(TestScenes.distinctColors(first)).as(id).isGreaterThan(50);
            assertThat(TestScenes.differingPixels(first, later)).as(id + " bewegt sich").isGreaterThan(50);
        }
    }

    @Test
    void stageRendersCharactersAndMovesOverTime() {
        Timeline timeline = TestScenes.timeline();
        Stage stage = Stage.build(timeline, TestScenes.rigs(), TestScenes.clips(timeline), 1);
        assertThat(stage.timeline()).isSameAs(timeline);
        assertThat(stage.charactersAt(0.1)).extracting(a -> a.id()).containsExactly("max");
        assertThat(stage.charactersAt(timeline.scenes().get(1).start() + 0.1)).hasSize(2);

        BufferedImage a = render(stage, 1.0);
        BufferedImage b = render(stage, 1.5);
        assertThat(TestScenes.distinctColors(a)).isGreaterThan(100);
        assertThat(TestScenes.differingPixels(a, b)).isGreaterThan(1000);
    }

    private static BufferedImage render(Stage stage, double t) {
        BufferedImage image = TestScenes.canvas();
        Graphics2D g = TestScenes.graphics(image);
        try {
            stage.render(g, t);
        } finally {
            g.dispose();
        }
        return image;
    }
}
