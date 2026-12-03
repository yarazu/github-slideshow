package de.acf.core.story;

/** Wie eine Figur zu Beginn der Szene ins Bild kommt. */
public enum Entrance {
    /** Steht von Anfang an auf ihrer Position. */
    NONE,
    /** Kommt von links ins Bild (Menschen gehen, Drohnen fliegen). */
    FROM_LEFT,
    /** Kommt von rechts ins Bild. */
    FROM_RIGHT,
    /** Fällt von oben ins Bild und landet. */
    FALL
}
