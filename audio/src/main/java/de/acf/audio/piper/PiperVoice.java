package de.acf.audio.piper;

import java.nio.file.Path;

/**
 * Eine installierte Piper-Stimme.
 *
 * @param name       Name der Stimme (z. B. "thorsten")
 * @param quality    Qualitätsstufe laut Dateiname (x_low, low, medium, high)
 * @param model      ONNX-Modell
 * @param config     zu verwendende Konfiguration (ggf. korrigierte Kopie)
 * @param sampleRate Abtastrate der erzeugten Aufnahmen
 * @param patched    ob die Konfiguration für ältere Stimmen korrigiert wurde
 */
public record PiperVoice(String name, String quality, Path model, Path config, int sampleRate, boolean patched) {
}
