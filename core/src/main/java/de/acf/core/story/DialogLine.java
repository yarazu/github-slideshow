package de.acf.core.story;

/**
 * Eine gesprochene Zeile. Die Animation setzt sich aus Ebenen zusammen, die frei kombinierbar
 * sind: Körper ({@link #action()}), Arme ({@link #gesture()}), Kopf ({@link #head()}) und
 * Gesicht ({@link #emotion()}).
 *
 * @param speaker    Kennung der sprechenden Figur
 * @param text       gesprochener Text (wird auch als Untertitel angezeigt)
 * @param emotion    Gesichtsausdruck (Standard: neutral)
 * @param action     Körperaktion (Standard: {@link Action#TALK})
 * @param to         Zielposition (0..1), nur bei {@link Action#WALK}
 * @param pauseAfter Pause nach der Zeile in Sekunden (optional)
 * @param gesture    Armgeste; {@code null} = der Scene Director wählt
 * @param head       Kopfbewegung; {@code null} = der Scene Director wählt
 * @param toward     Figur, zu der gegangen wird ({@link Action#WALK}, {@link Action#MEET})
 * @param lookAt     Figur, die der Sprecher während der Zeile anschaut; {@code null} = automatisch
 */
public record DialogLine(
        String speaker,
        String text,
        Emotion emotion,
        Action action,
        Double to,
        Double pauseAfter,
        Gesture gesture,
        HeadMove head,
        String toward,
        String lookAt) {

    public DialogLine {
        emotion = emotion == null ? Emotion.NEUTRAL : emotion;
        action = action == null ? Action.TALK : action;
    }

    /** Ohne die Felder aus Meilenstein 6 (Geste, Kopf, Interaktion). */
    public DialogLine(String speaker, String text, Emotion emotion, Action action, Double to, Double pauseAfter) {
        this(speaker, text, emotion, action, to, pauseAfter, null, null, null, null);
    }

    /** Kurzform für eine einfache Zeile ohne Bewegung. */
    public static DialogLine of(String speaker, String text, Emotion emotion) {
        return new DialogLine(speaker, text, emotion, Action.TALK, null, null);
    }

    /** Geste, die tatsächlich gilt: Feld {@code gesture}, sonst die alte Schreibweise über {@code action}. */
    public Gesture effectiveGesture() {
        if (gesture != null) {
            return gesture;
        }
        return switch (action) {
            case GESTURE -> Gesture.EXPLAIN;
            case SHRUG -> Gesture.SHRUG;
            case CHEER -> Gesture.CHEER;
            default -> Gesture.NONE;
        };
    }

    public DialogLine withDirection(Action newAction, Gesture newGesture, HeadMove newHead, String newLookAt) {
        return new DialogLine(speaker, text, emotion, newAction, to, pauseAfter, newGesture, newHead, toward,
                newLookAt);
    }
}
