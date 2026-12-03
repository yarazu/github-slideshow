package de.acf.persistence;

/** Art eines Workflow-Laufs. */
public enum RunKind {
    FILE("datei", "Video aus Story-Datei"),
    TOPIC("thema", "Video aus Thema");

    private final String dbValue;
    private final String label;

    RunKind(String dbValue, String label) {
        this.dbValue = dbValue;
        this.label = label;
    }

    public String dbValue() {
        return dbValue;
    }

    public String label() {
        return label;
    }

    static RunKind fromDb(String value) {
        for (RunKind kind : values()) {
            if (kind.dbValue.equals(value)) {
                return kind;
            }
        }
        throw new PersistenceException("Unbekannte Laufart in der Datenbank: " + value);
    }
}
