package de.acf.animation.scene;

import de.acf.animation.draw.Draw;
import de.acf.core.story.TimeOfDay;
import de.acf.core.timeline.Staging;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Alle Hintergrundvorlagen zu allen Tageszeiten und mit eigener Farbe; Galerie unter build/galerie. */
class BackgroundGalleryTest {

    static int[] render(Background background, double t) {
        BufferedImage image = new BufferedImage((int) Staging.WORLD_WIDTH / 4, (int) Staging.FRAME_HEIGHT / 4,
                BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        Draw.quality(g);
        g.scale(0.25, 0.25);
        background.paintStatic(g);
        background.paintAnimated(g, t);
        if (background.mood() != null) {
            g.setColor(background.mood());
            g.fill(Draw.rect(0, 0, Staging.WORLD_WIDTH, Staging.FRAME_HEIGHT));
        }
        g.dispose();
        return image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
    }

    @Test
    void eightTemplatesWithTimeOfDayAndColor() throws Exception {
        assertThat(Backgrounds.IDS).hasSize(8);
        int cw = (int) Staging.WORLD_WIDTH / 4;
        int ch = (int) Staging.FRAME_HEIGHT / 4;
        TimeOfDay[] times = TimeOfDay.values();
        BufferedImage sheet = new BufferedImage(cw * (times.length + 1), ch * Backgrounds.IDS.size(),
                BufferedImage.TYPE_INT_RGB);
        for (int row = 0; row < Backgrounds.IDS.size(); row++) {
            String id = Backgrounds.IDS.get(row);
            List<int[]> variants = new ArrayList<>();
            for (int col = 0; col <= times.length; col++) {
                Scenery scenery = col < times.length ? new Scenery(times[col], null)
                        : Scenery.of(null, "#7E57C2");
                int[] pixels = render(Backgrounds.create(id, scenery), 2.0);
                for (int[] other : variants) {
                    assertThat(pixels).as(id + " " + scenery).isNotEqualTo(other);
                }
                variants.add(pixels);
                sheet.setRGB(col * cw, row * ch, cw, ch, pixels, 0, cw);
            }
            // bewegte Teile bewegen sich
            Background background = Backgrounds.create(id);
            assertThat(render(background, 0.5)).as(id + " bewegt sich").isNotEqualTo(render(background, 3.0));
        }
        Path dir = Path.of("build/galerie");
        Files.createDirectories(dir);
        ImageIO.write(sheet, "png", dir.resolve("hintergruende.png").toFile());
    }
}
