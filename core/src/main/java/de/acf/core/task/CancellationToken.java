package de.acf.core.task;

/**
 * Signal zum Abbrechen einer laufenden Aufgabe. Wird von allen langen
 * Arbeitsschritten (Sprachausgabe, Rendern, externe Prozesse) regelmäßig geprüft.
 */
public final class CancellationToken {

    private volatile boolean cancelled;

    /** Ein Token, das nie abgebrochen wird. */
    public static CancellationToken none() {
        return new CancellationToken();
    }

    public void cancel() {
        cancelled = true;
    }

    public boolean isCancelled() {
        return cancelled;
    }

    /** Wirft {@link CancelledException}, wenn der Abbruch angefordert wurde. */
    public void throwIfCancelled() {
        if (cancelled) {
            throw new CancelledException();
        }
    }
}
