package de.acf.core.story;

/** Tageszeit einer Szene; bestimmt Himmel und Licht des Hintergrunds. */
public enum TimeOfDay {
    MORNING("Morgen"), DAY("Tag"), EVENING("Abend"), NIGHT("Nacht");

    private final String label;

    TimeOfDay(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
