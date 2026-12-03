package de.acf.render.encode;

import java.awt.Graphics2D;

/** Zeichnet ein Videobild. Wird von mehreren Threads gleichzeitig aufgerufen. */
@FunctionalInterface
public interface FrameSource {

    /**
     * @param frameIndex Nummer des Bildes ab 0
     * @param g          Zeichenfläche in Videoauflösung, Qualitätseinstellungen gesetzt
     */
    void render(int frameIndex, Graphics2D g);
}
