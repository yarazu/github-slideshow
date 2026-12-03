package de.acf.persistence;

/** Herkunft einer Story. */
public enum StorySource {
    AI("ki", "KI"),
    FILE("datei", "Story-Datei"),
    SAMPLE("beispiel", "Beispielgeschichte (Fallback ohne Schlüssel)");

    private final String dbValue;
    private final String label;

    StorySource(String dbValue, String label) {
        this.dbValue = dbValue;
        this.label = label;
    }

    public String dbValue() {
        return dbValue;
    }

    public String label() {
        return label;
    }

    static StorySource fromDb(String value) {
        for (StorySource source : values()) {
            if (source.dbValue.equals(value)) {
                return source;
            }
        }
        throw new PersistenceException("Unbekannte Story-Herkunft in der Datenbank: " + value);
    }
}
