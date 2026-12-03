package de.acf.core.timeline;

import de.acf.core.story.Entrance;

/**
 * Feste Regeln der Bühne: Bildgröße im Referenzraum, Bodenhöhe,
 * Gehgeschwindigkeit, Dauer von Auftritten und Standardpausen.
 * Alle Längen in Pixeln des Referenzbildes 1080x1920 (9:16), Zeiten in Sekunden.
 */
public final class Staging {

    /** Breite des Referenzbildes. */
    public static final double FRAME_WIDTH = 1080;
    /** Höhe des Referenzbildes. */
    public static final double FRAME_HEIGHT = 1920;
    /** Breite der Szenenwelt (breiter als das Bild, damit die Kamera schwenken kann). */
    public static final double WORLD_WIDTH = 1620;
    /** y-Koordinate des Bodens, auf dem die Figuren stehen. */
    public static final double GROUND_Y = 1720;
    /** Gehgeschwindigkeit in Pixel pro Sekunde. */
    public static final double WALK_SPEED = 330;
    /** Dauer des Abbremsens am Ende eines Gangs. */
    public static final double WALK_DECELERATION = 0.4;
    /** Wie weit außerhalb des Bildes (in Bildbreiten) ein Auftritt von der Seite beginnt. */
    public static final double OFFSTAGE_DISTANCE = 0.3;
    /** Zeitpunkt der Landung bei {@link Entrance#FALL}. */
    public static final double FALL_LANDING = 0.7;
    /** Gesamtdauer von {@link Entrance#FALL} inklusive Stauchen und Aufrichten. */
    public static final double FALL_DURATION = 1.25;

    public static final double DEFAULT_PAUSE_BEFORE = 0.4;
    public static final double DEFAULT_LINE_PAUSE = 0.35;
    public static final double DEFAULT_SCENE_PAUSE_AFTER = 0.7;

    private Staging() {
    }

    /** Wandelt eine Bühnenposition (0 = linker Bildrand, 1 = rechter Bildrand) in eine Welt-x-Koordinate um. */
    public static double worldX(double position) {
        return (WORLD_WIDTH - FRAME_WIDTH) / 2 + position * FRAME_WIDTH;
    }

    /** Startposition (Bühnenkoordinate) eines Auftritts. */
    public static double entranceStart(Entrance entrance, double position) {
        return switch (entrance) {
            case FROM_LEFT -> -OFFSTAGE_DISTANCE;
            case FROM_RIGHT -> 1 + OFFSTAGE_DISTANCE;
            case NONE, FALL -> position;
        };
    }

    /** Dauer eines Auftritts in Sekunden. */
    public static double entranceDuration(Entrance entrance, double position) {
        return switch (entrance) {
            case NONE -> 0;
            case FALL -> FALL_DURATION;
            case FROM_LEFT, FROM_RIGHT -> walkDuration(entranceStart(entrance, position), position);
        };
    }

    /** Ab wann eine Figur nach Szenenbeginn sprechen kann (beim Fallen erst nach der Landung). */
    public static double speakableAfter(Entrance entrance) {
        return entrance == Entrance.FALL ? FALL_LANDING + 0.15 : 0;
    }

    /** Gehdauer zwischen zwei Bühnenpositionen bei normalem Tempo inklusive Abbremsen. */
    public static double walkDuration(double fromPosition, double toPosition) {
        return Math.abs(toPosition - fromPosition) * FRAME_WIDTH / WALK_SPEED + WALK_DECELERATION / 2;
    }
}
