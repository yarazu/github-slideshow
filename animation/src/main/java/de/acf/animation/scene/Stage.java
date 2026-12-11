package de.acf.animation.scene;

import de.acf.animation.draw.Draw;
import de.acf.animation.motion.CharacterAnimator;
import de.acf.animation.motion.SpeechClip;
import de.acf.animation.rig.CharacterRig;
import de.acf.core.story.Prop;
import de.acf.animation.style.StyleProfile;
import de.acf.core.story.Scene;
import de.acf.core.story.Transition;
import de.acf.core.story.Story;
import de.acf.core.timeline.LineTiming;
import de.acf.core.timeline.SceneTiming;
import de.acf.core.timeline.Staging;
import de.acf.core.timeline.Timeline;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Die ganze animierte Geschichte: wählt zu jedem Zeitpunkt die passende Szene und zeichnet sie.
 * Nach dem Aufbau unveränderlich; {@link #render(Graphics2D, double)} darf parallel aufgerufen werden.
 */
public final class Stage {

    /** Auflösungsfaktor der vorberechneten Hintergrundebene (Reserve für Kamerazoom). */
    static final double LAYER_SCALE = 1.25;
    /** Dauer eines Übergangs (Blende, Wischen, Zoom), je zur Hälfte vor und nach dem Szenenwechsel. */
    public static final double TRANSITION = 0.7;
    /** Verzögerung, mit der ein Portal nach Beginn seiner Zeile erscheint. */
    static final double PORTAL_DELAY = 0.4;

    private final Timeline timeline;
    private final List<SceneRenderer> scenes;

    private Stage(Timeline timeline, List<SceneRenderer> scenes) {
        this.timeline = timeline;
        this.scenes = List.copyOf(scenes);
    }

    /**
     * Prüft, ob alle Hintergründe und Elemente einer Story gezeichnet werden können.
     *
     * @return Liste verständlicher Fehlermeldungen, leer wenn alles passt
     */
    public static List<String> check(Story story) {
        List<String> errors = new ArrayList<>();
        for (Scene scene : story.scenes()) {
            if (!Backgrounds.IDS.contains(scene.background())) {
                errors.add("Szene " + scene.number() + ": unbekannter Hintergrund '" + scene.background()
                        + "'. Verfügbar: " + String.join(", ", Backgrounds.IDS) + ".");
            }
            for (Prop prop : scene.props()) {
                if (!PortalProp.TYPE.equals(prop.type())) {
                    errors.add("Szene " + scene.number() + ": unbekanntes Element '" + prop.type()
                            + "'. Verfügbar: " + PortalProp.TYPE + ".");
                }
            }
        }
        return errors;
    }

    /**
     * Baut die Bühne aus Zeitplan, Figuren und Sprach-Clips.
     *
     * @param timeline Zeitplan aus den gemessenen Audiolängen
     * @param rigs     Rig je Figuren-Kennung
     * @param clips    Lautstärkeverläufe aller Dialogzeilen
     * @param seed     Startwert für reproduzierbare Details
     */
    public static Stage build(Timeline timeline, Map<String, CharacterRig> rigs, List<SpeechClip> clips, long seed) {
        return build(timeline, rigs, clips, seed, StyleProfile.MODERN);
    }

    /**
     * Wie oben, mit Zeichenstil für die Hintergründe (Figuren bekommen den Stil über ihre Rigs).
     */
    public static Stage build(Timeline timeline, Map<String, CharacterRig> rigs, List<SpeechClip> clips, long seed,
                              StyleProfile style) {
        Map<String, Background> backgrounds = new HashMap<>();
        Map<String, BufferedImage> layers = new HashMap<>();
        List<SceneRenderer> renderers = new ArrayList<>();
        boolean previousPortal = false;
        List<SceneTiming> timings = timeline.scenes();
        for (int i = 0; i < timings.size(); i++) {
            SceneTiming timing = timings.get(i);
            Scene scene = timing.scene();
            Scenery scenery = Scenery.of(scene.time(), scene.color());
            String key = scene.background() + "|" + scene.time() + "|" + scene.color();
            Background background = backgrounds.computeIfAbsent(key, k -> Backgrounds.create(scene.background(),
                    scenery));
            BufferedImage layer = layers.computeIfAbsent(key, k -> renderStatic(background, style));
            List<CharacterAnimator> characters = CharacterAnimator.forScene(timing, rigs, clips, seed);
            PortalProp portal = null;
            for (Prop prop : scene.props()) {
                if (PortalProp.TYPE.equals(prop.type())) {
                    portal = new PortalProp(background.portalAnchor(), portalTime(timing, prop));
                }
            }
            boolean last = i == timings.size() - 1;
            boolean flashOut = portal != null && !last;
            renderers.add(new SceneRenderer(timing, background, layer, LAYER_SCALE, characters, portal,
                    flashOut, previousPortal));
            previousPortal = flashOut;
        }
        return new Stage(timeline, renderers);
    }

    private static double portalTime(SceneTiming timing, Prop prop) {
        if (prop.appearAtLine() == null) {
            return timing.start() + 0.3;
        }
        LineTiming line = timing.lines().get(prop.appearAtLine() - 1);
        return line.start() + PORTAL_DELAY;
    }

    private static BufferedImage renderStatic(Background background, StyleProfile style) {
        int width = (int) Math.ceil(Staging.WORLD_WIDTH * LAYER_SCALE);
        int height = (int) Math.ceil(Staging.FRAME_HEIGHT * LAYER_SCALE);
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        try {
            Draw.quality(g);
            g.scale(LAYER_SCALE, LAYER_SCALE);
            background.paintStatic(g);
        } finally {
            g.dispose();
        }
        style.filter(image);
        return image;
    }

    public Timeline timeline() {
        return timeline;
    }

    /** Zeichnet das Bild zum Zeitpunkt {@code t} (Sekunden ab Videostart) in den Referenzraum 1080x1920. */
    public void render(Graphics2D g, double t) {
        int index = timeline.sceneIndexAt(t);
        int into = -1;
        if (index > 0 && t - scenes.get(index).timing().start() < TRANSITION / 2) {
            into = index;
        } else if (index + 1 < scenes.size() && scenes.get(index + 1).timing().start() - t < TRANSITION / 2) {
            into = index + 1;
        }
        Transition transition = into < 0 ? Transition.CUT : transitionInto(into);
        if (transition == Transition.CUT || transition == Transition.AUTO) {
            scenes.get(index).render(g, t);
            return;
        }
        double u = (t - (scenes.get(into).timing().start() - TRANSITION / 2)) / TRANSITION;
        Transitions.draw(g, transition, Math.max(0, Math.min(1, u)), frame(scenes.get(into - 1), t),
                frame(scenes.get(into), t));
    }

    /** Übergang in die Szene {@code index} (in der Story festgelegt bzw. vom Scene Director gewählt). */
    public Transition transitionInto(int index) {
        return scenes.get(index).timing().scene().transition();
    }

    private static BufferedImage frame(SceneRenderer scene, double t) {
        BufferedImage image = new BufferedImage((int) Staging.FRAME_WIDTH, (int) Staging.FRAME_HEIGHT,
                BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        try {
            Draw.quality(g);
            scene.render(g, t);
        } finally {
            g.dispose();
        }
        return image;
    }

    /** Figuren der Szene, die zum Zeitpunkt {@code t} läuft (z. B. für Prüfungen und Tests). */
    public List<CharacterAnimator> charactersAt(double t) {
        return scenes.get(timeline.sceneIndexAt(t)).characters();
    }
}
