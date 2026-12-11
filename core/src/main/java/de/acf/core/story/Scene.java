package de.acf.core.story;

import java.util.List;

/**
 * Eine Szene der Geschichte.
 *
 * @param number      laufende Nummer (aufsteigend, ab 1)
 * @param beat        Abschnitt der Story-Struktur (optional)
 * @param title       kurze Beschreibung (optional)
 * @param background  Kennung des Hintergrunds (z. B. "wohnzimmer")
 * @param camera      Kamerabewegung (Standard: statisch)
 * @param characters  Figuren im Bild mit Position und Auftritt
 * @param props       zusätzliche animierte Elemente (M1: Portal)
 * @param lines       Dialogzeilen in Sprechreihenfolge
 * @param pauseBefore Pause vor der ersten Zeile in Sekunden (optional)
 * @param pauseAfter  Pause nach der letzten Zeile in Sekunden (optional)
 */
public record Scene(
        int number,
        StoryBeat beat,
        String title,
        String background,
        CameraMove camera,
        List<Placement> characters,
        List<Prop> props,
        List<DialogLine> lines,
        Double pauseBefore,
        Double pauseAfter,
        Transition transition,
        TimeOfDay time,
        String color) {

    public Scene {
        camera = camera == null ? CameraMove.AUTO : camera;
        transition = transition == null ? Transition.AUTO : transition;
        characters = characters == null ? List.of() : List.copyOf(characters);
        props = props == null ? List.of() : List.copyOf(props);
        lines = lines == null ? List.of() : List.copyOf(lines);
    }

    /** Ohne die Felder aus Meilenstein 6 (Übergang, Tageszeit, Farbe). */
    public Scene(int number, StoryBeat beat, String title, String background, CameraMove camera,
                 List<Placement> characters, List<Prop> props, List<DialogLine> lines, Double pauseBefore,
                 Double pauseAfter) {
        this(number, beat, title, background, camera, characters, props, lines, pauseBefore, pauseAfter, null, null,
                null);
    }

    /** Kopie mit anderer Kamera, anderem Übergang und anderen Zeilen (für den Scene Director). */
    public Scene directed(CameraMove newCamera, Transition newTransition, List<DialogLine> newLines) {
        return new Scene(number, beat, title, background, newCamera, characters, props, newLines, pauseBefore,
                pauseAfter, newTransition, time, color);
    }

    public boolean hasProp(String type) {
        return props.stream().anyMatch(p -> type.equals(p.type()));
    }

    public Placement placementOf(String characterId) {
        return characters.stream()
                .filter(p -> p.id().equals(characterId))
                .findFirst()
                .orElse(null);
    }
}
