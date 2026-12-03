package de.acf.audio;

import de.acf.core.AcfException;

/** Fehler beim Aufruf eines externen Programms (FFmpeg, FFprobe, Piper) mit verständlicher Meldung. */
public class ToolException extends AcfException {

    public ToolException(String message) {
        super(message);
    }

    public ToolException(String message, Throwable cause) {
        super(message, cause);
    }
}
