package de.acf.cli;

import de.acf.audio.ToolPaths;
import de.acf.core.AcfException;
import de.acf.core.json.JsonFormatException;
import de.acf.core.story.StoryValidationException;
import de.acf.core.task.CancellationToken;
import de.acf.core.task.CancelledException;
import de.acf.render.VideoPipeline;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.PrintStream;
import java.nio.file.Path;
import java.util.Locale;

/** Rendert eine Story-Datei mit der Video-Pipeline und meldet das Ergebnis auf der Konsole. */
final class Renderer {

    private static final Logger LOG = LoggerFactory.getLogger(Renderer.class);

    private Renderer() {
    }

    static void printTools(PrintStream console, ToolPaths tools) {
        console.println("FFmpeg:  " + tools.ffmpeg());
        console.println("FFprobe: " + tools.ffprobe());
        console.println("Piper:   " + tools.piper());
        console.println("Stimmen: " + tools.voices());
        console.println();
    }

    /** @return Rückgabewert für das Programm ({@link Main#OK}, {@link Main#QA_FAILED}, …) */
    static int render(PrintStream console, ToolPaths tools, Path story, Path output, VideoPipeline.Settings settings,
                      CancellationToken token) {
        try {
            VideoPipeline.Result result = new VideoPipeline(tools).run(story, output, settings,
                    new ConsoleProgress(console), token);
            console.println();
            console.println(result.qa().toText());
            console.println("Ausgabe (" + settings.label() + "):");
            console.println(String.format(Locale.ROOT, "  Video:       %s (%.2f s, %dx%d, %d fps)", result.video(),
                    result.plannedDuration(), VideoPipeline.WIDTH, VideoPipeline.HEIGHT, VideoPipeline.FPS));
            console.println("  Untertitel:  " + result.subtitles());
            console.println("  QA-Bericht:  " + result.report());
            console.println("  Standbilder: " + result.stills().get(0).getParent() + " (" + result.stills().size()
                    + " Bilder + " + result.overview().getFileName() + ")");
            console.println();
            console.println("Hinweis: Technische Prüfungen ersetzen keine Sichtkontrolle – bitte Video ansehen.");
            return result.qa().passed() ? Main.OK : Main.QA_FAILED;
        } catch (CancelledException e) {
            console.println();
            console.println("Abgebrochen.");
            return Main.CANCELLED;
        } catch (StoryValidationException | JsonFormatException e) {
            console.println();
            console.println("FEHLER in der Story-Datei: " + e.getMessage());
            return Main.INPUT_ERROR;
        } catch (AcfException e) {
            console.println();
            console.println("FEHLER: " + e.getMessage());
            LOG.error("Erzeugung fehlgeschlagen", e);
            return Main.RUNTIME_ERROR;
        } catch (RuntimeException e) {
            console.println();
            console.println("Unerwarteter Fehler: " + e + " (Details in logs/acf.log)");
            LOG.error("Unerwarteter Fehler", e);
            return Main.RUNTIME_ERROR;
        }
    }
}
