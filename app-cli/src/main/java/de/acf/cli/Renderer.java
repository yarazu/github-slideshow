package de.acf.cli;

import de.acf.audio.ToolPaths;
import de.acf.persistence.Database;
import de.acf.render.VideoPipeline;
import de.acf.render.workflow.VideoWorkflow;

import java.io.PrintStream;
import java.util.Locale;

/** Gibt Programme und das Ergebnis eines Laufs auf der Konsole aus. */
final class Renderer {

    private Renderer() {
    }

    static void printTools(PrintStream console, ToolPaths tools) {
        console.println("FFmpeg:  " + tools.ffmpeg());
        console.println("FFprobe: " + tools.ffprobe());
        console.println("Piper:   " + tools.piper());
        console.println("Stimmen: " + tools.voices());
        console.println();
    }

    /**
     * Gibt das Ergebnis aus.
     *
     * @return Rückgabewert für das Programm ({@link Main#OK}, {@link Main#QA_FAILED}, …)
     */
    static int report(PrintStream console, VideoWorkflow.Result result, Database db) {
        VideoPipeline.Result video = result.video();
        if (video != null) {
            console.println();
            console.println(video.qa().toText());
            console.println("Ausgabe:");
            console.println(String.format(Locale.ROOT, "  Video:       %s (%.2f s, %dx%d, %d fps)", video.video(),
                    video.plannedDuration(), VideoPipeline.WIDTH, VideoPipeline.HEIGHT, VideoPipeline.FPS));
            console.println("  Untertitel:  " + video.subtitles());
            console.println("  QA-Bericht:  " + video.report());
            console.println("  Standbilder: " + video.stills().get(0).getParent() + " (" + video.stills().size()
                    + " Bilder + " + video.overview().getFileName() + ")");
            if (result.ledger() != null && !result.ledger().entries().isEmpty()) {
                console.println("  KI-Kosten:   " + video.video().resolveSibling("ki-kosten.json"));
            }
            console.println();
            console.println("Hinweis: Technische Prüfungen ersetzen keine Sichtkontrolle – bitte Video ansehen.");
        } else if (result.outcome() == VideoWorkflow.Outcome.CANCELLED) {
            console.println();
            console.println("Abgebrochen.");
        } else if (result.outcome() != VideoWorkflow.Outcome.DUPLICATE) {
            console.println();
            console.println("FEHLER: " + result.error());
        }
        if (result.warning() != null) {
            console.println("WARNUNG: " + result.warning());
        }
        if (result.runId() != null) {
            console.println("Verlauf: gespeichert als Lauf " + result.runId() + " in " + db.file()
                    + " (Details: acf laeufe zeigen " + result.runId() + ")");
        }
        return exitCode(result.outcome());
    }

    static int exitCode(VideoWorkflow.Outcome outcome) {
        return switch (outcome) {
            case SUCCEEDED -> Main.OK;
            case QA_FAILED -> Main.QA_FAILED;
            case DUPLICATE, INPUT_ERROR -> Main.INPUT_ERROR;
            case AI_ERROR -> Main.AI_ERROR;
            case FAILED -> Main.RUNTIME_ERROR;
            case CANCELLED -> Main.CANCELLED;
        };
    }
}
