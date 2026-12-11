package de.acf.core.story;

/** Gesichtsausdruck einer Dialogzeile (die 7 Ausdrücke aus docs/VISION.md). */
public enum Emotion {
    NEUTRAL("neutral"),
    HAPPY("glücklich"),
    SAD("traurig"),
    ANGRY("wütend"),
    SURPRISED("überrascht"),
    SCARED("verängstigt"),
    CONFUSED("verwirrt");

    private final String label;

    Emotion(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
