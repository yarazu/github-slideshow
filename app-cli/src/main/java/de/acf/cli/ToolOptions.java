package de.acf.cli;

import de.acf.audio.ToolPaths;
import de.acf.core.story.AnimationStyle;
import de.acf.render.VideoPipeline;
import de.acf.render.encode.EncoderSettings;
import picocli.CommandLine.Option;

import java.nio.file.Path;

/** Gemeinsame Optionen für Programme und Videoqualität (für alle Befehle, die rendern). */
final class ToolOptions {

    @Option(names = "--ffmpeg", paramLabel = "DATEI", description = "Pfad zu FFmpeg (sonst ACF_FFMPEG, tools/ oder PATH)")
    Path ffmpeg;

    @Option(names = "--ffprobe", paramLabel = "DATEI", description = "Pfad zu FFprobe (sonst ACF_FFPROBE, neben FFmpeg oder PATH)")
    Path ffprobe;

    @Option(names = "--piper", paramLabel = "DATEI", description = "Pfad zu Piper (sonst ACF_PIPER, tools/piper/ oder PATH)")
    Path piper;

    @Option(names = "--voices", paramLabel = "ORDNER", description = "Ordner mit Piper-Stimmen (sonst ACF_VOICES oder tools/voices/)")
    Path voices;

    @Option(names = "--threads", paramLabel = "ANZAHL", description = "Parallele Zeichen-Threads (Standard: Prozessorkerne - 1)")
    Integer threads;

    @Option(names = "--crf", paramLabel = "ZAHL", defaultValue = "" + EncoderSettings.DEFAULT_CRF,
            description = "Videoqualität für x264, kleiner = besser (Standard: ${DEFAULT-VALUE})")
    int crf;

    @Option(names = "--preset", paramLabel = "NAME", defaultValue = EncoderSettings.DEFAULT_PRESET,
            description = "x264-Voreinstellung, z. B. fast oder medium (Standard: ${DEFAULT-VALUE})")
    String preset;

    @Option(names = "--stil", paramLabel = "NAME",
            description = "Zeichenstil: modern, minimalist oder comic (Standard: wie in der Story, sonst modern)")
    String style;

    /** Prüft die Qualitätseinstellungen; wirft {@link IllegalArgumentException} mit verständlicher Meldung. */
    VideoPipeline.Settings settings() {
        new EncoderSettings(VideoPipeline.WIDTH, VideoPipeline.HEIGHT, VideoPipeline.FPS, crf, preset, "", "");
        VideoPipeline.Settings defaults = VideoPipeline.Settings.defaults();
        AnimationStyle animationStyle = null;
        if (style != null) {
            try {
                animationStyle = AnimationStyle.valueOf(style.strip().toUpperCase(java.util.Locale.ROOT));
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException("--stil muss modern, minimalist oder comic sein.");
            }
        }
        return new VideoPipeline.Settings(threads != null ? Math.max(1, threads) : defaults.threads(), crf, preset,
                defaults.seed(), defaults.label(), defaults.detail(), animationStyle);
    }

    /** Sucht FFmpeg, FFprobe, Piper und Stimmen; wirft {@link de.acf.core.AcfException}, wenn etwas fehlt. */
    ToolPaths tools() {
        return ToolPaths.resolve(new ToolPaths.Overrides(ffmpeg, ffprobe, piper, voices), Path.of("tools"),
                System.getenv());
    }
}
