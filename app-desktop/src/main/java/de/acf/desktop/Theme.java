package de.acf.desktop;

import java.util.Objects;

/** Das gemeinsame Farbschema (Dark Mode) aller Fenster. */
final class Theme {

    private Theme() {
    }

    static String stylesheet() {
        return Objects.requireNonNull(Theme.class.getResource("theme.css"), "theme.css fehlt").toExternalForm();
    }
}
