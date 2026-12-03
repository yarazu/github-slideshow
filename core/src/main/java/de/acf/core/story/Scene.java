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
        Double pauseAfter) {

    public Scene {
        camera = camera == null ? CameraMove.STATIC : camera;
        characters = characters == null ? List.of() : List.copyOf(characters);
        props = props == null ? List.of() : List.copyOf(props);
        lines = lines == null ? List.of() : List.copyOf(lines);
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
