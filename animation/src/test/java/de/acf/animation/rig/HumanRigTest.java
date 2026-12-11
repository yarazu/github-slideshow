package de.acf.animation.rig;

import de.acf.animation.draw.Draw;
import de.acf.animation.pose.Channel;
import de.acf.animation.pose.Pose;
import de.acf.core.character.AgeGroup;
import de.acf.core.character.BodyType;
import de.acf.core.character.BottomStyle;
import de.acf.core.character.CharacterPreset;
import de.acf.core.character.CharacterPresets;
import de.acf.core.character.HairStyle;
import de.acf.core.character.TopStyle;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class HumanRigTest {

    static final int GROUND = 1200;

    static CharacterPreset variant(BodyType body, AgeGroup age, HairStyle hair, TopStyle top, BottomStyle bottom) {
        CharacterPreset max = CharacterPresets.builtIn("max");
        return CharacterPresets.validated(new CharacterPreset(2, 1, "test", "Test", "human", "", "", "thorsten",
                "#FFFFFF", 1.0, 7, body, age, hair, top, bottom, max.colors()));
    }

    /** Zeichnet die Figur mit Fußpunkt (x, GROUND) auf eine transparente Fläche. */
    static BufferedImage render(CharacterRig rig, Pose pose, double x, int width) {
        BufferedImage image = new BufferedImage(width, 1300, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        try {
            Draw.quality(g);
            Pose p = pose.copy().set(Channel.X, x).set(Channel.Y, GROUND);
            rig.draw(g, p, GROUND);
        } finally {
            g.dispose();
        }
        return image;
    }

    /** Kleinstes Rechteck mit sichtbaren Pixeln: {minX, minY, maxX, maxY}. */
    static int[] bounds(BufferedImage image) {
        return bounds(image, 1);
    }

    /** Wie {@link #bounds(BufferedImage)}, nur Pixel mit mindestens {@code minAlpha} Deckkraft. */
    static int[] bounds(BufferedImage image, int minAlpha) {
        int minX = Integer.MAX_VALUE;
        int minY = Integer.MAX_VALUE;
        int maxX = -1;
        int maxY = -1;
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                if ((image.getRGB(x, y) >>> 24) >= minAlpha) {
                    minX = Math.min(minX, x);
                    minY = Math.min(minY, y);
                    maxX = Math.max(maxX, x);
                    maxY = Math.max(maxY, y);
                }
            }
        }
        return new int[] {minX, minY, maxX, maxY};
    }

    static int[] pixels(BufferedImage image, int x0, int y0, int w, int h) {
        return image.getRGB(x0, y0, w, h, null, 0, w);
    }

    @Test
    void everyPartRendersAndStandsOnTheGround() throws Exception {
        List<CharacterPreset> variants = new ArrayList<>();
        for (HairStyle hair : HairStyle.values()) {
            variants.add(variant(BodyType.AVERAGE, AgeGroup.ADULT, hair, TopStyle.TSHIRT, BottomStyle.PANTS));
        }
        for (TopStyle top : TopStyle.values()) {
            variants.add(variant(BodyType.AVERAGE, AgeGroup.ADULT, HairStyle.SHORT, top, BottomStyle.PANTS));
        }
        for (BottomStyle bottom : BottomStyle.values()) {
            variants.add(variant(BodyType.AVERAGE, AgeGroup.ADULT, HairStyle.LONG, TopStyle.SWEATER, bottom));
        }
        for (BodyType body : BodyType.values()) {
            for (AgeGroup age : AgeGroup.values()) {
                variants.add(variant(body, age, HairStyle.CURLY, TopStyle.HOODIE, BottomStyle.SHORTS));
            }
        }
        int cell = 520;
        BufferedImage sheet = new BufferedImage(cell * 8, 1300 * ((variants.size() + 7) / 8),
                BufferedImage.TYPE_INT_RGB);
        Graphics2D g = sheet.createGraphics();
        g.setColor(new Color(0xE8EEF5));
        g.fillRect(0, 0, sheet.getWidth(), sheet.getHeight());
        for (int i = 0; i < variants.size(); i++) {
            HumanRig rig = new HumanRig(variants.get(i));
            BufferedImage image = render(rig, new Pose(), cell / 2.0, cell);
            int[] box = bounds(image, 255);
            assertThat(box[2]).as("sichtbar: " + i).isGreaterThan(0);
            // Schuhsohle samt Kontur endet auf dem Boden bei y = 1000 (halbe Strichstärke darunter)
            assertThat(box[3]).as("Fußpunkt " + i).isBetween(GROUND - 4, GROUND + 6);
            assertThat(box[1]).as("passt ins Bild " + i).isGreaterThan(0);
            g.drawImage(image, (i % 8) * cell, (i / 8) * 1300, null);
        }
        g.dispose();
        Path out = Path.of("build/galerie");
        Files.createDirectories(out);
        ImageIO.write(sheet, "png", out.resolve("figuren.png").toFile());
    }

    @Test
    void childrenAreSmallerWithRelativelyLargerHeads() {
        HumanRig adult = new HumanRig(variant(BodyType.AVERAGE, AgeGroup.ADULT, HairStyle.SHORT, TopStyle.TSHIRT,
                BottomStyle.PANTS));
        HumanRig child = new HumanRig(variant(BodyType.AVERAGE, AgeGroup.CHILD, HairStyle.SHORT, TopStyle.TSHIRT,
                BottomStyle.PANTS));
        assertThat(child.faceHeight()).isLessThan(adult.faceHeight() * 0.8);
        assertThat(child.legLength()).isLessThan(adult.legLength());
    }

    @Test
    void sameFigureAndPoseRendersPixelIdenticalEverywhere() {
        CharacterPreset preset = variant(BodyType.STURDY, AgeGroup.SENIOR, HairStyle.BUN, TopStyle.SHIRT,
                BottomStyle.SKIRT).withColor("top", "#D94F70");
        // Zweites Rig aus dem gespeicherten JSON (wie nach dem Laden aus der Datenbank)
        CharacterPreset reloaded = CharacterPresets.parse(CharacterPresets.toJson(preset), "Test");
        Pose pose = new Pose().set(Channel.SHOULDER_R, 70).set(Channel.ELBOW_R, 40).set(Channel.SMILE, 0.8)
                .set(Channel.MOUTH_OPEN, 0.4).set(Channel.LOOK_X, 0.5);
        BufferedImage a = render(new HumanRig(preset), pose, 400, 1600);
        BufferedImage b = render(Rigs.create(reloaded), pose, 1100, 1600);
        int[] boxA = bounds(a);
        int[] boxB = bounds(b);
        int w = boxA[2] - boxA[0] + 1;
        int h = boxA[3] - boxA[1] + 1;
        assertThat(boxB[2] - boxB[0] + 1).isEqualTo(w);
        assertThat(boxB[1]).isEqualTo(boxA[1]);
        assertThat(pixels(b, boxB[0], boxB[1], w, h)).isEqualTo(pixels(a, boxA[0], boxA[1], w, h));
    }

    @Test
    void differentPartsLookDifferent() {
        Pose pose = new Pose();
        Map<String, int[]> seen = new java.util.HashMap<>();
        for (HairStyle hair : HairStyle.values()) {
            BufferedImage image = render(new HumanRig(variant(BodyType.AVERAGE, AgeGroup.ADULT, hair, TopStyle.TSHIRT,
                    BottomStyle.PANTS)), pose, 300, 600);
            int[] all = pixels(image, 0, 0, 600, 1300);
            for (int[] other : seen.values()) {
                assertThat(all).as(hair.name()).isNotEqualTo(other);
            }
            seen.put(hair.name(), all);
        }
    }
}
