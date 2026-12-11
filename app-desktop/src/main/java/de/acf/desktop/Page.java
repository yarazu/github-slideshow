package de.acf.desktop;

import javafx.scene.Node;

/** Eine Seite im Inhaltsbereich des Hauptfensters. */
interface Page {

    Node view();

    /** Wird bei jedem Anzeigen aufgerufen (z. B. um Daten neu zu laden). */
    default void shown() {
    }

    /** Wird aufgerufen, wenn eine andere Seite angezeigt wird (z. B. um Animationen anzuhalten). */
    default void hidden() {
    }
}
