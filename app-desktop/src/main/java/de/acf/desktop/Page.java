package de.acf.desktop;

import javafx.scene.Node;

/** Eine Seite im Inhaltsbereich des Hauptfensters. */
interface Page {

    Node view();

    /** Wird bei jedem Anzeigen aufgerufen (z. B. um Daten neu zu laden). */
    default void shown() {
    }
}
