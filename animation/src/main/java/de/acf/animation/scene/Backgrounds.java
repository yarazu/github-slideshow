package de.acf.animation.scene;

import de.acf.core.AcfException;

import java.util.List;

/** Verzeichnis der mitgelieferten, im Code gezeichneten Hintergründe. */
public final class Backgrounds {

    /** Kennungen aller verfügbaren Hintergründe. */
    public static final List<String> IDS = List.of(LivingRoom.ID, FutureCity.ID, TimeOffice.ID);

    private Backgrounds() {
    }

    /** Kurzbeschreibung für Anzeigen und den Story-Prompt. */
    public static String describe(String id) {
        return switch (id) {
            case LivingRoom.ID -> "gemütliches Wohnzimmer am Abend: Fenster mit Sonnenuntergang, Sofa, Fernseher, "
                    + "Stehlampe, Wanduhr";
            case FutureCity.ID -> "Stadt im Jahr 2526 am Abend: Neon-Hochhäuser, Schwebebahn, fliegende Autos, "
                    + "Holo-Werbung, Planet am Himmel";
            case TimeOffice.ID -> "Wartesaal einer Zukunftsbehörde (Zeitamt): Infobildschirm mit Laufschrift, "
                    + "rückwärts laufende Uhr, Wartestühle, Nummernautomat";
            default -> throw new AcfException("Unbekannter Hintergrund '" + id + "'.");
        };
    }

    public static Background create(String id) {
        return switch (id) {
            case LivingRoom.ID -> new LivingRoom();
            case FutureCity.ID -> new FutureCity();
            case TimeOffice.ID -> new TimeOffice();
            default -> throw new AcfException("Unbekannter Hintergrund '" + id + "'. Verfügbar: "
                    + String.join(", ", IDS) + ".");
        };
    }
}
