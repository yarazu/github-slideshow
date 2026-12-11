package de.acf.core.character;

/** Unterteil einer menschlichen Figur. Im JSON kleingeschrieben (z. B. "pants"). */
public enum BottomStyle {
    PANTS("Lange Hose"),
    SHORTS("Kurze Hose"),
    SKIRT("Rock");

    private final String label;

    BottomStyle(String label) {
        this.label = label;
    }

    /** Deutsche Bezeichnung für die Oberfläche und den Prompt. */
    public String label() {
        return label;
    }
}
