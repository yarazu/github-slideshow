package de.acf.core.story;

/** Armebene einer Dialogzeile; kombinierbar mit jeder Körperaktion und Emotion. */
public enum Gesture {
    /** Ausdrücklich keine Geste (der Scene Director wählt dann auch keine). */
    NONE,
    /** Erklärende Geste mit einem Arm. */
    EXPLAIN,
    /** Schulterzucken. */
    SHRUG,
    /** Jubeln mit beiden Armen. */
    CHEER,
    /** Zeigen: Arm ausgestreckt zur angesprochenen Figur (bzw. zur Bildmitte). */
    POINT,
    /** Winken. */
    WAVE
}
