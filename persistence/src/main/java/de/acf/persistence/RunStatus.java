package de.acf.persistence;

/**
 * Status eines Laufs und seiner Schritte. Schritte verwenden nur {@link #RUNNING},
 * {@link #SUCCEEDED}, {@link #FAILED} und {@link #CANCELLED}.
 */
public enum RunStatus {
    RUNNING("laeuft", "läuft"),
    SUCCEEDED("erfolgreich", "erfolgreich"),
    QA_FAILED("qa_fehlgeschlagen", "Video erzeugt, QA fehlgeschlagen"),
    FAILED("fehlgeschlagen", "fehlgeschlagen"),
    CANCELLED("abgebrochen", "abgebrochen");

    private final String dbValue;
    private final String label;

    RunStatus(String dbValue, String label) {
        this.dbValue = dbValue;
        this.label = label;
    }

    public String dbValue() {
        return dbValue;
    }

    public String label() {
        return label;
    }

    static RunStatus fromDb(String value) {
        for (RunStatus status : values()) {
            if (status.dbValue.equals(value)) {
                return status;
            }
        }
        throw new PersistenceException("Unbekannter Status in der Datenbank: " + value);
    }
}
