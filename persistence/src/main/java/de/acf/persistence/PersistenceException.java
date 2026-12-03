package de.acf.persistence;

import de.acf.core.AcfException;

/** Lesen oder Schreiben in der Datenbank ist fehlgeschlagen. */
public final class PersistenceException extends AcfException {

    public PersistenceException(String message) {
        super(message);
    }

    public PersistenceException(String message, Throwable cause) {
        super(message, cause);
    }
}
