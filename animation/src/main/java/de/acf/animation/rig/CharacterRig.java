package de.acf.animation.rig;

import de.acf.animation.pose.Pose;

import java.awt.Graphics2D;

/** Zeichnet eine Figur aus ihren Einzelteilen anhand einer {@link Pose}. */
public interface CharacterRig {

    /**
     * Zeichnet die Figur in Weltkoordinaten.
     *
     * @param g       Zeichenfläche (Welt-Transformation bereits gesetzt)
     * @param pose    aktuelle Pose
     * @param groundY Höhe des Bodens (für den Schatten)
     */
    void draw(Graphics2D g, Pose pose, double groundY);

    /** Abstand vom Bezugspunkt {@code Y} der Pose zur Gesichtsmitte (für den Kamerafokus). */
    double faceHeight();

    /** Ob die Figur Beine hat und gehen kann. */
    boolean canWalk();

    /** Beinlänge (Oberschenkel + Schienbein) im Rig-Raum, für Schrittweite und Fußhöhe beim Gehen. */
    default double legLength() {
        return HumanRig.DEFAULT_LEG_LENGTH;
    }

    /** Größenfaktor der Figur aus dem Preset. */
    double scale();
}
