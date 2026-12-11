package de.acf.core.character;

/** Oberteil einer menschlichen Figur. Im JSON kleingeschrieben (z. B. "tshirt"). */
public enum TopStyle {
    TSHIRT("T-Shirt"),
    HOODIE("Kapuzenpulli"),
    SHIRT("Hemd"),
    SWEATER("Ringelpulli");

    private final String label;

    TopStyle(String label) {
        this.label = label;
    }

    /** Deutsche Bezeichnung für die Oberfläche und den Prompt. */
    public String label() {
        return label;
    }
}
