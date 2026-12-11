package de.acf.core.story;

/**
 * Körperebene einer Dialogzeile (was die Figur mit dem ganzen Körper tut). Die Werte
 * {@link #GESTURE}, {@link #SHRUG} und {@link #CHEER} stammen aus Meilenstein 1 und wirken
 * auf die Arme; neue Geschichten verwenden dafür das Feld {@code gesture}.
 */
public enum Action {
    /** Sprechen mit natürlichen Kopf- und Handbewegungen (Standard). */
    TALK,
    /** Erklärende Geste mit einem Arm (wie {@code gesture: explain}). */
    GESTURE,
    /** Schulterzucken mit beiden Armen (wie {@code gesture: shrug}). */
    SHRUG,
    /** Jubeln: beide Arme hoch, kleiner Hüpfer (wie {@code gesture: cheer}). */
    CHEER,
    /** Während des Sprechens gehen: zur Position {@link DialogLine#to()} oder zur Figur {@link DialogLine#toward()}. */
    WALK,
    /** Hinsetzen (die Figur bleibt sitzen, bis sie aufspringt oder geht). */
    SIT,
    /** Aufspringen (aus dem Sitzen aufstehen bzw. hochspringen). */
    JUMP_UP,
    /** Erschrecken: zurückzucken, Arme hoch, zittern. */
    STARTLE,
    /** Aufeinander zugehen: Sprecher und {@link DialogLine#toward()} treffen sich in der Mitte. */
    MEET
}
