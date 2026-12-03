package de.acf.animation.scene;

import de.acf.core.AcfException;

import java.util.List;

/** Verzeichnis der mitgelieferten, im Code gezeichneten Hintergründe. */
public final class Backgrounds {

    /** Kennungen aller verfügbaren Hintergründe. */
    public static final List<String> IDS = List.of(LivingRoom.ID, FutureCity.ID, TimeOffice.ID);

    private Backgrounds() {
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
