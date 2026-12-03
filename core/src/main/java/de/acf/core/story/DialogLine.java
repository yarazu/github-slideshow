package de.acf.core.story;

/**
 * Eine gesprochene Zeile.
 *
 * @param speaker    Kennung der sprechenden Figur
 * @param text       gesprochener Text (wird auch als Untertitel angezeigt)
 * @param emotion    Gesichtsausdruck (Standard: neutral)
 * @param action     Bewegung beim Sprechen (Standard: {@link Action#TALK})
 * @param to         Zielposition (0..1), nur bei {@link Action#WALK}
 * @param pauseAfter Pause nach der Zeile in Sekunden (optional)
 */
public record DialogLine(
        String speaker,
        String text,
        Emotion emotion,
        Action action,
        Double to,
        Double pauseAfter) {

    public DialogLine {
        emotion = emotion == null ? Emotion.NEUTRAL : emotion;
        action = action == null ? Action.TALK : action;
    }

    /** Kurzform für eine einfache Zeile ohne Bewegung. */
    public static DialogLine of(String speaker, String text, Emotion emotion) {
        return new DialogLine(speaker, text, emotion, Action.TALK, null, null);
    }
}
