package de.acf.core.character;

/** Körperform einer menschlichen Figur. Im JSON kleingeschrieben (z. B. "slim"). */
public enum BodyType {
    SLIM("schlank"),
    AVERAGE("normal"),
    STURDY("kräftig");

    private final String label;

    BodyType(String label) {
        this.label = label;
    }

    /** Deutsche Bezeichnung für die Oberfläche und den Prompt. */
    public String label() {
        return label;
    }
}
