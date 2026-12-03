package de.acf.core.json;

import de.acf.core.AcfException;

/** Eine JSON-Datei (Story, Preset) ist nicht lesbar oder hat ein falsches Format. */
public final class JsonFormatException extends AcfException {

    public JsonFormatException(String message) {
        super(message);
    }

    public JsonFormatException(String message, Throwable cause) {
        super(message, cause);
    }
}
