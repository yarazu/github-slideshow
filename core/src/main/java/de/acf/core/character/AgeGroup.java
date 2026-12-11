package de.acf.core.character;

/** Altersdarstellung einer menschlichen Figur. Im JSON kleingeschrieben (z. B. "child"). */
public enum AgeGroup {
    CHILD("Kind"),
    ADULT("Erwachsen"),
    SENIOR("Senior");

    private final String label;

    AgeGroup(String label) {
        this.label = label;
    }

    /** Deutsche Bezeichnung für die Oberfläche und den Prompt. */
    public String label() {
        return label;
    }
}
