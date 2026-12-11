package de.acf.animation.scene;

import de.acf.animation.camera.Camera;
import de.acf.animation.camera.CameraDirector;
import de.acf.animation.easing.Easing;
import de.acf.animation.motion.CharacterAnimator;
import de.acf.core.timeline.SceneTiming;
import de.acf.core.timeline.Staging;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.util.List;

import static de.acf.animation.draw.Draw.alpha;
import static de.acf.animation.draw.Draw.hex;
import static de.acf.animation.draw.Draw.rect;

/**
 * Zeichnet eine Szene: Hintergrund (vorberechnete Ebene + bewegte Teile), Portal,
 * Figuren und Lichtblitz beim Wechsel durch ein Portal. Threadsicher.
 */
final class SceneRenderer {

    static final double FLASH_OUT = 0.35;
    static final double FLASH_IN = 0.4;
    private static final Color FLASH = hex("#F7F0FF");

    private final SceneTiming timing;
    private final Background background;
    private final BufferedImage staticLayer;
    private final double layerScale;
    private final List<CharacterAnimator> characters;
    private final CameraDirector camera;
    private final PortalProp portal;
    private final boolean flashOut;
    private final boolean flashIn;

    SceneRenderer(SceneTiming timing, Background background, BufferedImage staticLayer, double layerScale,
                  List<CharacterAnimator> characters, PortalProp portal, boolean flashOut, boolean flashIn) {
        this.timing = timing;
        this.background = background;
        this.staticLayer = staticLayer;
        this.layerScale = layerScale;
        this.characters = List.copyOf(characters);
        this.camera = new CameraDirector(timing, characters);
        this.portal = portal;
        this.flashOut = flashOut;
        this.flashIn = flashIn;
    }

    SceneTiming timing() {
        return timing;
    }

    List<CharacterAnimator> characters() {
        return characters;
    }

    Camera cameraAt(double t) {
        return camera.cameraAt(t);
    }

    /** Zeichnet das Bild zum Zeitpunkt {@code t} (Sekunden ab Videostart) in den Referenzraum 1080x1920. */
    void render(Graphics2D g, double t) {
        Graphics2D world = (Graphics2D) g.create();
        try {
            world.transform(camera.cameraAt(t).transform());
            world.drawImage(staticLayer, AffineTransform.getScaleInstance(1 / layerScale, 1 / layerScale), null);
            background.paintAnimated(world, t - timing.start());
            java.awt.Color mood = background.mood();
            if (mood != null) {
                world.setColor(mood);
                world.fill(rect(0, 0, Staging.WORLD_WIDTH, Staging.FRAME_HEIGHT));
            }
            if (portal != null) {
                portal.draw(world, t);
            }
            for (CharacterAnimator character : characters) {
                Stool.drawFor(world, character);
            }
            for (CharacterAnimator character : characters) {
                character.draw(world, t);
            }
        } finally {
            world.dispose();
        }
        double flash = flashAmount(t);
        if (flash > 0) {
            g.setColor(alpha(FLASH, flash));
            g.fill(rect(0, 0, Staging.FRAME_WIDTH, Staging.FRAME_HEIGHT));
        }
    }

    /** Deckkraft des weißen Blitzes beim Szenenwechsel durch ein Portal (0..1). */
    double flashAmount(double t) {
        double local = t - timing.start();
        double amount = 0;
        if (flashOut && local > timing.duration() - FLASH_OUT) {
            amount = Easing.EASE_IN_QUAD.apply((local - (timing.duration() - FLASH_OUT)) / FLASH_OUT);
        }
        if (flashIn && local < FLASH_IN) {
            amount = Math.max(amount, 1 - Easing.EASE_OUT_QUAD.apply(local / FLASH_IN));
        }
        return amount;
    }
}
