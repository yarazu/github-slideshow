package de.acf.core.task;

import de.acf.core.AcfException;

/** Die Aufgabe wurde auf Wunsch des Nutzers abgebrochen. */
public final class CancelledException extends AcfException {

    public CancelledException() {
        super("Vorgang wurde abgebrochen.");
    }
}
