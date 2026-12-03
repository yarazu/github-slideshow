package de.acf.desktop;

import javafx.application.Platform;

/** Kleine Hilfen für den JavaFX-UI-Thread. */
final class Fx {

    private Fx() {
    }

    /** Führt {@code action} im UI-Thread aus (sofort, wenn schon dort). */
    static void later(Runnable action) {
        if (Platform.isFxApplicationThread()) {
            action.run();
        } else {
            Platform.runLater(action);
        }
    }
}
