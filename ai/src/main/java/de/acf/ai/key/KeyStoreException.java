package de.acf.ai.key;

import de.acf.core.AcfException;

/** Lesen, Speichern oder Löschen in der Schlüsselablage ist fehlgeschlagen. */
public final class KeyStoreException extends AcfException {

    public KeyStoreException(String message) {
        super(message);
    }

    public KeyStoreException(String message, Throwable cause) {
        super(message, cause);
    }
}
