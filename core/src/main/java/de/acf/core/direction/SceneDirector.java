package de.acf.core.direction;

import de.acf.core.story.Action;
import de.acf.core.story.CameraMove;
import de.acf.core.story.CastMember;
import de.acf.core.story.DialogLine;
import de.acf.core.story.Emotion;
import de.acf.core.story.Entrance;
import de.acf.core.story.Gesture;
import de.acf.core.story.HeadMove;
import de.acf.core.story.Placement;
import de.acf.core.story.Scene;
import de.acf.core.story.Story;
import de.acf.core.story.StoryBeat;
import de.acf.core.story.TimeOfDay;
import de.acf.core.story.Transition;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Scene Director: wählt per festem Regelwerk (keine KI, kein Zufall) für alles, was die Story
 * offen lässt, Armgeste, Kopfbewegung, Blickziel, Erschrecken, Kamera und Übergang. Was in der
 * Story ausdrücklich steht, bleibt unverändert. Dieselbe Story ergibt immer dieselbe Regie.
 *
 * <h2>Regeln für Dialogzeilen (nur wenn das Feld fehlt)</h2>
 * <ul>
 *   <li><b>Blickziel</b>: nennt die Zeile den Namen einer anderen Figur der Szene, schaut der Sprecher sie an.</li>
 *   <li><b>Erschrecken</b>: erste verängstigte Zeile einer Figur pro Szene ohne andere Körperaktion → {@code startle}.</li>
 *   <li><b>Geste</b>, erste zutreffende Regel gewinnt:
 *     <ol>
 *       <li>Begrüßung oder Abschied am Zeilenanfang („Hallo“, „Tschüss“ …) → winken</li>
 *       <li>Hinweiswörter („schau“, „da drüben“, „sieh mal“ …) → zeigen</li>
 *       <li>wütend und eine andere Figur in der Szene → zeigen</li>
 *       <li>glücklich mit Ausrufezeichen → jubeln (höchstens einmal pro Figur und Szene)</li>
 *       <li>verwirrt, oder Frage mit „warum/wieso/was soll“ → Schulterzucken</li>
 *       <li>lange Zeile (über 70 Zeichen) → erklärende Geste, aber nicht zweimal hintereinander bei derselben Figur</li>
 *       <li>sonst keine Geste</li>
 *     </ol></li>
 *   <li><b>Kopf</b>: „Ja/Genau/Stimmt“ am Anfang → nicken; „Nein/Niemals“ → Kopfschütteln; verwirrt oder
 *       verängstigt → Kopfdrehen (umschauen); sonst nichts.</li>
 * </ul>
 * <h2>Regeln für Szenen (nur bei {@code auto})</h2>
 * <ul>
 *   <li><b>Kamera</b>: erste Szene → heranfahren; letzte Szene → herausfahren; Auftritt von links/rechts →
 *       Schwenk in Laufrichtung; Konflikt/Höhepunkt oder überwiegend starke Gefühle (wütend, verängstigt,
 *       überrascht) → heranfahren; sonst statisch.</li>
 *   <li><b>Übergang</b>: erste Szene, gleiche Umgebung oder Portal in der Szene davor → Schnitt; Höhepunkt → Zoom;
 *       andere Tageszeit → Blende; sonst bei Wechsel der Umgebung Wischen (Auflösung/Abschluss: Blende).</li>
 * </ul>
 */
public final class SceneDirector {

    static final int LONG_LINE = 70;
    private static final Pattern GREETING = Pattern.compile(
            "^(hallo|hi|hey|huhu|tschüss|tschau|ciao|servus|moin|willkommen|auf wiedersehen|bis bald|bis später"
                    + "|guten (morgen|tag|abend))\\b.*", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern POINTING = Pattern.compile(
            ".*\\b(schau|schaut|guck|guckt|sieh|seht|da drüben|dort drüben|dort hinten|da hinten|da vorne)\\b.*",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern WHY = Pattern.compile(".*\\b(warum|wieso|weshalb|was soll)\\b.*\\?.*",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern YES = Pattern.compile("^(ja|jawohl|genau|stimmt|klar|okay|ok)\\b.*",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern NO = Pattern.compile("^(nein|niemals|auf keinen fall|nee|nö)\\b.*",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    private SceneDirector() {
    }

    /** Story mit vollständiger Regie (keine {@code auto}- oder leeren Regiefelder mehr). */
    public static Story direct(Story story) {
        List<Scene> scenes = new ArrayList<>();
        Map<String, String> names = new HashMap<>();
        for (CastMember member : story.characters()) {
            names.put(member.id(), member.name());
        }
        for (int i = 0; i < story.scenes().size(); i++) {
            Scene scene = story.scenes().get(i);
            Scene previous = i > 0 ? story.scenes().get(i - 1) : null;
            boolean last = i == story.scenes().size() - 1;
            List<DialogLine> lines = directLines(scene, names);
            CameraMove camera = scene.camera() == CameraMove.AUTO ? camera(scene, i == 0, last) : scene.camera();
            Transition transition = scene.transition() == Transition.AUTO ? transition(scene, previous)
                    : scene.transition();
            scenes.add(scene.directed(camera, transition, lines));
        }
        return story.withScenes(scenes);
    }

    // ------------------------------------------------------------------ Zeilen

    private static List<DialogLine> directLines(Scene scene, Map<String, String> names) {
        Set<String> onStage = new LinkedHashSet<>();
        scene.characters().forEach(p -> onStage.add(p.id()));
        Set<String> startled = new HashSet<>();
        Set<String> cheered = new HashSet<>();
        Map<String, Gesture> lastGesture = new HashMap<>();
        List<DialogLine> result = new ArrayList<>();
        for (DialogLine line : scene.lines()) {
            String text = line.text() == null ? "" : line.text().strip();
            String speaker = line.speaker();
            boolean partner = onStage.size() > 1;

            String lookAt = line.lookAt();
            if (lookAt == null) {
                lookAt = mentioned(text, speaker, onStage, names);
            }

            Action action = line.action();
            if (action == Action.TALK && line.gesture() == null && line.emotion() == Emotion.SCARED
                    && startled.add(speaker)) {
                action = Action.STARTLE;
            }

            Gesture gesture = line.gesture();
            boolean legacyGesture = line.action() == Action.GESTURE || line.action() == Action.SHRUG
                    || line.action() == Action.CHEER;
            if (gesture == null && !legacyGesture) {
                gesture = gesture(line, text, partner, cheered, lastGesture.get(speaker));
            }
            if (gesture != null) {
                lastGesture.put(speaker, gesture);
            }

            HeadMove head = line.head();
            if (head == null) {
                head = head(line, text);
            }
            result.add(line.withDirection(action, gesture, head, lookAt));
        }
        return result;
    }

    private static Gesture gesture(DialogLine line, String text, boolean partner, Set<String> cheered,
                                   Gesture previous) {
        if (GREETING.matcher(text).matches()) {
            return Gesture.WAVE;
        }
        if (POINTING.matcher(text).matches()) {
            return Gesture.POINT;
        }
        if (line.emotion() == Emotion.ANGRY && partner) {
            return Gesture.POINT;
        }
        if (line.emotion() == Emotion.HAPPY && text.endsWith("!") && cheered.add(line.speaker())) {
            return Gesture.CHEER;
        }
        if (line.emotion() == Emotion.CONFUSED || WHY.matcher(text).matches()) {
            return Gesture.SHRUG;
        }
        if (text.length() > LONG_LINE && previous != Gesture.EXPLAIN) {
            return Gesture.EXPLAIN;
        }
        return Gesture.NONE;
    }

    private static HeadMove head(DialogLine line, String text) {
        if (YES.matcher(text).matches()) {
            return HeadMove.NOD;
        }
        if (NO.matcher(text).matches()) {
            return HeadMove.SHAKE;
        }
        if (line.emotion() == Emotion.CONFUSED || line.emotion() == Emotion.SCARED) {
            return HeadMove.TURN;
        }
        return HeadMove.NONE;
    }

    /** Erste andere Figur der Szene, deren Name in der Zeile vorkommt. */
    private static String mentioned(String text, String speaker, Set<String> onStage, Map<String, String> names) {
        String lower = text.toLowerCase(Locale.ROOT);
        for (String id : onStage) {
            String name = names.get(id);
            if (id.equals(speaker) || name == null || name.isBlank()) {
                continue;
            }
            for (String part : name.toLowerCase(Locale.ROOT).split("\\s+")) {
                if (part.length() >= 3 && Pattern.compile("\\b" + Pattern.quote(part) + "\\b",
                        Pattern.UNICODE_CASE).matcher(lower).find()) {
                    return id;
                }
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ Szenen

    private static CameraMove camera(Scene scene, boolean first, boolean last) {
        if (first) {
            return CameraMove.PUSH_IN;
        }
        if (last) {
            return CameraMove.PULL_OUT;
        }
        for (Placement placement : scene.characters()) {
            if (placement.entrance() == Entrance.FROM_LEFT) {
                return CameraMove.PAN_RIGHT;
            }
            if (placement.entrance() == Entrance.FROM_RIGHT) {
                return CameraMove.PAN_LEFT;
            }
        }
        long strong = scene.lines().stream().filter(l -> l.emotion() == Emotion.ANGRY
                || l.emotion() == Emotion.SCARED || l.emotion() == Emotion.SURPRISED).count();
        if (scene.beat() == StoryBeat.KONFLIKT || scene.beat() == StoryBeat.HOEHEPUNKT
                || (!scene.lines().isEmpty() && strong * 2 > scene.lines().size())) {
            return CameraMove.PUSH_IN;
        }
        return CameraMove.STATIC;
    }

    private static Transition transition(Scene scene, Scene previous) {
        if (previous == null || previous.hasProp("portal")) {
            return Transition.CUT;
        }
        if (scene.beat() == StoryBeat.HOEHEPUNKT) {
            return Transition.ZOOM;
        }
        TimeOfDay before = previous.time();
        TimeOfDay now = scene.time();
        if (before != null && now != null && before != now) {
            return Transition.FADE;
        }
        if (scene.background() != null && scene.background().equals(previous.background())) {
            return Transition.CUT;
        }
        return scene.beat() == StoryBeat.AUFLOESUNG || scene.beat() == StoryBeat.ABSCHLUSS
                ? Transition.FADE : Transition.WIPE;
    }
}
