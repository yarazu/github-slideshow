package de.acf.core.story;

/** Zeichenstil eines Videos (Linienstärke, Farbpalette, Schattierung). */
public enum AnimationStyle {
    MODERN("Modern 2D Cartoon"),
    MINIMALIST("Minimalist Cartoon"),
    COMIC("Comic Animation");

    private final String label;

    AnimationStyle(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
