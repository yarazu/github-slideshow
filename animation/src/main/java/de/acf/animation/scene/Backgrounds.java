package de.acf.animation.scene;

import de.acf.core.AcfException;

import java.util.List;

/** Verzeichnis der mitgelieferten, im Code gezeichneten Hintergründe. */
public final class Backgrounds {

    /** Kennungen aller verfügbaren Hintergründe. */
    public static final List<String> IDS = List.of(LivingRoom.ID, FutureCity.ID, TimeOffice.ID, Park.ID,
            Classroom.ID, Kitchen.ID, Beach.ID, Office.ID);

    private Backgrounds() {
    }

    /** Kurzbeschreibung für Anzeigen und den Story-Prompt. */
    public static String describe(String id) {
        return switch (id) {
            case LivingRoom.ID -> "gemütliches Wohnzimmer (Standard: Abend): Fenster mit Sonnenuntergang, Sofa, Fernseher, "
                    + "Stehlampe, Wanduhr";
            case FutureCity.ID -> "Stadt im Jahr 2526 (Standard: Abend): Neon-Hochhäuser, Schwebebahn, fliegende Autos, "
                    + "Holo-Werbung, Planet am Himmel";
            case TimeOffice.ID -> "Wartesaal einer Zukunftsbehörde (Zeitamt): Infobildschirm mit Laufschrift, "
                    + "rückwärts laufende Uhr, Wartestühle, Nummernautomat";
            case Park.ID -> "Stadtpark mit Bäumen, Weg, Parkbank, Laterne und Blumen";
            case Classroom.ID -> "Klassenzimmer mit Tafel, Fenster, Uhr, Postern und Lehrerpult";
            case Kitchen.ID -> "Küche mit Fliesen, Herd und dampfendem Topf, Kühlschrank, Fenster";
            case Beach.ID -> "Sandstrand mit Meer und Wellen, Palme, Sonnenschirm, Möwen";
            case Office.ID -> "Büro mit Fensterfront zur Skyline, Schreibtisch mit Monitor, Whiteboard, Pflanze";
            default -> throw new AcfException("Unbekannter Hintergrund '" + id + "'.");
        };
    }

    public static Background create(String id) {
        return create(id, Scenery.DEFAULT);
    }

    /** Hintergrund mit Tageszeit und Hauptfarbe. */
    public static Background create(String id, Scenery scenery) {
        return switch (id) {
            case LivingRoom.ID -> new LivingRoom(scenery);
            case FutureCity.ID -> new FutureCity(scenery);
            case TimeOffice.ID -> new TimeOffice(scenery);
            case Park.ID -> new Park(scenery);
            case Classroom.ID -> new Classroom(scenery);
            case Kitchen.ID -> new Kitchen(scenery);
            case Beach.ID -> new Beach(scenery);
            case Office.ID -> new Office(scenery);
            default -> throw new AcfException("Unbekannter Hintergrund '" + id + "'. Verfügbar: "
                    + String.join(", ", IDS) + ".");
        };
    }
}
