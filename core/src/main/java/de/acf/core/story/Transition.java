package de.acf.core.story;

/** Übergang in eine Szene (von der vorherigen). */
public enum Transition {
    /** Der Scene Director wählt. */
    AUTO,
    /** Harter Schnitt. */
    CUT,
    /** Überblendung. */
    FADE,
    /** Wischen: die neue Szene schiebt sich von rechts ins Bild. */
    WIPE,
    /** Zoom: in die alte Szene hinein, die neue zoomt heraus. */
    ZOOM
}
