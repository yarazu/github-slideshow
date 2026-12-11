package de.acf.core.story;

/** Kamerabewegung über die gesamte Szene. */
public enum CameraMove {
    /** Der Scene Director wählt (Standard, wenn nichts angegeben ist). */
    AUTO,
    STATIC,
    /** Langsames Heranzoomen. */
    PUSH_IN,
    /** Langsames Herauszoomen. */
    PULL_OUT,
    /** Schwenk von rechts zur Bildmitte. */
    PAN_LEFT,
    /** Schwenk von links zur Bildmitte. */
    PAN_RIGHT
}
