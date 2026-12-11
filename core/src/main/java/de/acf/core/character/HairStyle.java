package de.acf.core.character;

/** Frisur einer menschlichen Figur. Im JSON kleingeschrieben (z. B. "spiky"). */
public enum HairStyle {
    SPIKY("Strubbelig"),
    SHORT("Kurz mit Scheitel"),
    LONG("Lang"),
    CURLY("Locken"),
    BUN("Dutt"),
    BALD("Glatze");

    private final String label;

    HairStyle(String label) {
        this.label = label;
    }

    /** Deutsche Bezeichnung für die Oberfläche und den Prompt. */
    public String label() {
        return label;
    }
}
