package de.acf.animation.pose;

/**
 * Animierbare Kanäle einer Figur mit ihrem Ruhewert.
 * Winkel in Grad; Arme und Beine: 0 = hängt senkrecht nach unten,
 * positive Werte heben das Glied nach außen (vom Körper weg).
 * "L" und "R" bezeichnen die Bildseite (links/rechts im Video).
 */
public enum Channel {
    /** Welt-x der Körpermitte. */
    X(0),
    /** Welt-y: bei Menschen die Fußsohle, bei Drohnen die Körpermitte. */
    Y(0),
    /** Vertikaler Versatz in Pixeln (negativ = nach oben), z. B. für Hüpfer. */
    LIFT(0),
    /** Vertikale Stauchung (1 = normal, kleiner = gestaucht). */
    SQUASH(1),
    /** Neigung des Oberkörpers (positiv = nach rechts). */
    BODY_LEAN(0),
    /** Atmung: vertikale Skalierung des Oberkörpers. */
    BREATH(1),
    /** Kopfneigung (positiv = im Uhrzeigersinn). */
    HEAD_TILT(0),
    /** Vertikaler Kopfversatz in Pixeln (negativ = nach oben). */
    HEAD_BOB(0),
    SHOULDER_L(8),
    ELBOW_L(6),
    SHOULDER_R(8),
    ELBOW_R(6),
    HIP_L(3),
    KNEE_L(0),
    /** Anheben des linken Beins beim Gehen (0..1, verkürzt den Oberschenkel). */
    LIFT_L(0),
    HIP_R(3),
    KNEE_R(0),
    LIFT_R(0),
    /** Augen offen (1) bis geschlossen (0). */
    EYE_OPEN(1),
    /** Weit aufgerissene Augen (0..1). */
    EYE_WIDE(0),
    /** Lachende, zusammengekniffene Augen (0..1). */
    EYE_SQUINT(0),
    /** Blickrichtung horizontal (-1 links .. 1 rechts). */
    LOOK_X(0),
    /** Blickrichtung vertikal (-1 oben .. 1 unten). */
    LOOK_Y(0),
    /** Drehung des Gesichts zur Seite (-1 .. 1), verschiebt die Gesichtszüge. */
    FACE_TURN(0),
    /** Augenbrauen anheben (-1 .. 1). */
    BROW_RAISE(0),
    /** Brauen schräg: positiv = innen tief (entschlossen), negativ = innen hoch (besorgt). */
    BROW_TILT(0),
    /** Brauen ungleich (verwirrt): positiv = linke Braue hoch, rechte tief. */
    BROW_ASYM(0),
    /** Mundöffnung (0..1), beim Sprechen aus der Lautstärke berechnet. */
    MOUTH_OPEN(0),
    /** Runder "O"-Mund (0..1). */
    MOUTH_ROUND(0),
    /** Lächeln (-1 traurig .. 1 breites Lächeln). */
    SMILE(0.15),
    /** Rote Wangen (0..1). */
    BLUSH(0);

    private final double rest;

    Channel(double rest) {
        this.rest = rest;
    }

    public double rest() {
        return rest;
    }
}
