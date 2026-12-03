package de.acf.core.story;

/** Was die sprechende Figur während ihrer Dialogzeile tut. */
public enum Action {
    /** Sprechen mit natürlichen Kopf- und Handbewegungen (Standard). */
    TALK,
    /** Erklärende Geste mit einem Arm. */
    GESTURE,
    /** Schulterzucken mit beiden Armen. */
    SHRUG,
    /** Jubeln: beide Arme hoch, kleiner Hüpfer. */
    CHEER,
    /** Während des Sprechens zur Position {@link DialogLine#to()} gehen. */
    WALK
}
