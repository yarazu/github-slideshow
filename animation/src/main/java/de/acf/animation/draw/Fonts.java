package de.acf.animation.draw;

import java.awt.Font;
import java.awt.FontFormatException;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;

/**
 * Mitgelieferte Schriftart Nunito (SIL Open Font License 1.1, siehe assets/LIZENZEN.md).
 * Wird aus dem Klassenpfad geladen, damit Videos auf jedem System gleich aussehen.
 */
public final class Fonts {

    private static final Font EXTRA_BOLD = load("fonts/Nunito-ExtraBold.ttf");
    private static final Font BLACK = load("fonts/Nunito-Black.ttf");

    private Fonts() {
    }

    public static Font extraBold(double size) {
        return EXTRA_BOLD.deriveFont((float) size);
    }

    public static Font black(double size) {
        return BLACK.deriveFont((float) size);
    }

    private static Font load(String resource) {
        try (InputStream in = Fonts.class.getClassLoader().getResourceAsStream(resource)) {
            if (in == null) {
                throw new IllegalStateException("Schriftdatei fehlt im Klassenpfad: " + resource);
            }
            return Font.createFont(Font.TRUETYPE_FONT, in);
        } catch (IOException e) {
            throw new UncheckedIOException("Schrift konnte nicht geladen werden: " + resource, e);
        } catch (FontFormatException e) {
            throw new IllegalStateException("Ungültige Schriftdatei: " + resource, e);
        }
    }
}
