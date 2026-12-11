package de.acf.core.story;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Prüft eine Story auf inhaltliche Fehler (fehlende Felder, unbekannte Figuren,
 * ungültige Wertebereiche). Liefert verständliche deutsche Fehlermeldungen.
 */
public final class StoryValidator {

    /** Maximale Länge einer Dialogzeile in Zeichen. */
    public static final int MAX_LINE_LENGTH = 280;
    /** Maximale Pause in Sekunden. */
    public static final double MAX_PAUSE = 5.0;

    private StoryValidator() {
    }

    public static List<String> validate(Story story) {
        List<String> errors = new ArrayList<>();
        if (story == null) {
            errors.add("Die Story ist leer.");
            return errors;
        }
        if (story.schemaVersion() != Story.CURRENT_SCHEMA_VERSION) {
            errors.add("Unbekannte schemaVersion " + story.schemaVersion()
                    + " (unterstützt: " + Story.CURRENT_SCHEMA_VERSION + ").");
        }
        if (isBlank(story.title())) {
            errors.add("Feld 'title' fehlt.");
        }
        if (isBlank(story.language())) {
            errors.add("Feld 'language' fehlt.");
        }
        Set<String> castIds = validateCast(story, errors);
        validateScenes(story, castIds, errors);
        return errors;
    }

    /** Wirft {@link StoryValidationException}, wenn die Story Fehler enthält. */
    public static void requireValid(Story story) {
        List<String> errors = validate(story);
        if (!errors.isEmpty()) {
            throw new StoryValidationException(errors);
        }
    }

    private static Set<String> validateCast(Story story, List<String> errors) {
        Set<String> ids = new HashSet<>();
        if (story.characters().isEmpty()) {
            errors.add("Es ist keine Figur definiert ('characters').");
        }
        for (int i = 0; i < story.characters().size(); i++) {
            CastMember member = story.characters().get(i);
            String where = "Figur " + (i + 1);
            if (member == null) {
                errors.add(where + ": Eintrag ist leer.");
                continue;
            }
            if (isBlank(member.id())) {
                errors.add(where + ": Feld 'id' fehlt.");
            } else if (!ids.add(member.id())) {
                errors.add(where + ": Die ID '" + member.id() + "' ist doppelt vergeben.");
            }
            if (isBlank(member.name())) {
                errors.add(where + ": Feld 'name' fehlt.");
            }
            if (isBlank(member.preset())) {
                errors.add(where + ": Feld 'preset' fehlt.");
            }
        }
        return ids;
    }

    private static void validateScenes(Story story, Set<String> castIds, List<String> errors) {
        if (story.scenes().isEmpty()) {
            errors.add("Die Story enthält keine Szenen ('scenes').");
            return;
        }
        int lastNumber = Integer.MIN_VALUE;
        for (Scene scene : story.scenes()) {
            if (scene == null) {
                errors.add("Eine Szene ist leer.");
                continue;
            }
            String where = "Szene " + scene.number();
            if (scene.number() < 1) {
                errors.add(where + ": Feld 'number' fehlt oder ist kleiner als 1.");
            } else if (scene.number() <= lastNumber) {
                errors.add(where + ": Szenennummern müssen eindeutig und aufsteigend sein.");
            }
            lastNumber = scene.number();
            if (isBlank(scene.background())) {
                errors.add(where + ": Feld 'background' fehlt.");
            }
            checkPause(scene.pauseBefore(), where + ": 'pauseBefore'", errors);
            checkPause(scene.pauseAfter(), where + ": 'pauseAfter'", errors);
            if (scene.color() != null && !scene.color().matches("#[0-9a-fA-F]{6}")) {
                errors.add(where + ": 'color' muss eine Farbe im Format #RRGGBB sein.");
            }
            Set<String> onStage = validatePlacements(scene, castIds, where, errors);
            validateLines(scene, onStage, where, errors);
            validateProps(scene, where, errors);
        }
    }

    private static Set<String> validatePlacements(Scene scene, Set<String> castIds, String where,
                                                  List<String> errors) {
        Set<String> onStage = new HashSet<>();
        if (scene.characters().isEmpty()) {
            errors.add(where + ": Es ist keine Figur platziert ('characters').");
        }
        for (Placement placement : scene.characters()) {
            if (placement == null || isBlank(placement.id())) {
                errors.add(where + ": Eine Platzierung hat keine Figur-ID.");
                continue;
            }
            if (!castIds.contains(placement.id())) {
                errors.add(where + ": Figur '" + placement.id()
                        + "' ist nicht in 'characters' der Story definiert.");
            }
            if (!onStage.add(placement.id())) {
                errors.add(where + ": Figur '" + placement.id() + "' ist doppelt platziert.");
            }
            if (placement.position() == null) {
                errors.add(where + ": Bei Figur '" + placement.id() + "' fehlt 'position'.");
            } else if (!inUnitRange(placement.position())) {
                errors.add(where + ": Position von '" + placement.id()
                        + "' muss zwischen 0 und 1 liegen.");
            }
        }
        return onStage;
    }

    private static void validateLines(Scene scene, Set<String> onStage, String where, List<String> errors) {
        if (scene.lines().isEmpty()) {
            errors.add(where + ": Die Szene hat keine Dialogzeilen ('lines').");
        }
        for (int j = 0; j < scene.lines().size(); j++) {
            DialogLine line = scene.lines().get(j);
            String lineWhere = where + ", Zeile " + (j + 1);
            if (line == null) {
                errors.add(lineWhere + ": Eintrag ist leer.");
                continue;
            }
            if (isBlank(line.speaker())) {
                errors.add(lineWhere + ": Feld 'speaker' fehlt.");
            } else if (!onStage.contains(line.speaker())) {
                errors.add(lineWhere + ": Sprecher '" + line.speaker()
                        + "' ist in dieser Szene nicht platziert.");
            }
            if (isBlank(line.text())) {
                errors.add(lineWhere + ": Text fehlt.");
            } else if (line.text().length() > MAX_LINE_LENGTH) {
                errors.add(lineWhere + ": Text ist zu lang (" + line.text().length()
                        + " Zeichen, höchstens " + MAX_LINE_LENGTH + ").");
            }
            if (line.action() == Action.WALK) {
                if (line.to() == null && line.toward() == null) {
                    errors.add(lineWhere + ": Bei action 'walk' fehlt die Zielposition 'to' oder die Figur 'toward'.");
                } else if (line.to() != null && line.toward() != null) {
                    errors.add(lineWhere + ": Bei action 'walk' entweder 'to' oder 'toward' angeben, nicht beides.");
                } else if (line.to() != null && !inUnitRange(line.to())) {
                    errors.add(lineWhere + ": 'to' muss zwischen 0 und 1 liegen.");
                }
            } else if (line.to() != null) {
                errors.add(lineWhere + ": 'to' ist nur bei action 'walk' erlaubt.");
            }
            if (line.action() == Action.MEET && line.toward() == null) {
                errors.add(lineWhere + ": Bei action 'meet' fehlt die Figur 'toward'.");
            }
            if (line.toward() != null) {
                if (line.action() != Action.WALK && line.action() != Action.MEET) {
                    errors.add(lineWhere + ": 'toward' ist nur bei action 'walk' oder 'meet' erlaubt.");
                }
                checkPartner(line.toward(), line, onStage, lineWhere + ": 'toward'", errors);
            }
            if (line.lookAt() != null) {
                checkPartner(line.lookAt(), line, onStage, lineWhere + ": 'lookAt'", errors);
            }
            if (line.gesture() != null && line.gesture() != Gesture.NONE && (line.action() == Action.GESTURE
                    || line.action() == Action.SHRUG || line.action() == Action.CHEER)) {
                errors.add(lineWhere + ": Geste doppelt angegeben – bei 'gesture' als action 'talk' verwenden.");
            }
            checkPause(line.pauseAfter(), lineWhere + ": 'pauseAfter'", errors);
        }
    }

    private static void checkPartner(String partner, DialogLine line, Set<String> onStage, String label,
                                     List<String> errors) {
        if (partner.equals(line.speaker())) {
            errors.add(label + " darf nicht die sprechende Figur selbst sein.");
        } else if (!onStage.contains(partner)) {
            errors.add(label + ": Figur '" + partner + "' ist in dieser Szene nicht platziert.");
        }
    }

    private static void validateProps(Scene scene, String where, List<String> errors) {
        for (Prop prop : scene.props()) {
            if (prop == null || isBlank(prop.type())) {
                errors.add(where + ": Ein Element in 'props' hat keinen 'type'.");
                continue;
            }
            Integer line = prop.appearAtLine();
            if (line != null && (line < 1 || line > scene.lines().size())) {
                errors.add(where + ": 'appearAtLine' von '" + prop.type()
                        + "' muss zwischen 1 und " + scene.lines().size() + " liegen.");
            }
        }
    }

    private static void checkPause(Double pause, String label, List<String> errors) {
        if (pause != null && (pause.isNaN() || pause < 0 || pause > MAX_PAUSE)) {
            errors.add(label + " muss zwischen 0 und " + MAX_PAUSE + " Sekunden liegen.");
        }
    }

    private static boolean inUnitRange(double value) {
        return !Double.isNaN(value) && value >= 0.0 && value <= 1.0;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
