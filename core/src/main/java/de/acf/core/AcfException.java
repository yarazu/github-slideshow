package de.acf.core;

/**
 * Erwarteter Fehler mit einer für Anwender verständlichen Meldung
 * (z. B. ungültige Story-Datei, fehlendes Programm, fehlgeschlagener Prozess).
 * Die Oberflächen zeigen {@link #getMessage()} ohne Stacktrace an.
 */
public class AcfException extends RuntimeException {

    public AcfException(String message) {
        super(message);
    }

    public AcfException(String message, Throwable cause) {
        super(message, cause);
    }
}
