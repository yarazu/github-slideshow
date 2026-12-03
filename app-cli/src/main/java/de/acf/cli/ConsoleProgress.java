package de.acf.cli;

import de.acf.render.VideoPipeline;

import java.io.PrintStream;
import java.util.Locale;

/** Zeigt den Fortschritt zeilenweise an (funktioniert auch, wenn die Ausgabe umgeleitet wird). */
final class ConsoleProgress implements VideoPipeline.Listener {

    private final PrintStream out;
    private final long started = System.nanoTime();
    private VideoPipeline.Step step;
    private long stepStarted;
    private int lastTenth = -1;

    ConsoleProgress(PrintStream out) {
        this.out = out;
    }

    @Override
    public void progress(VideoPipeline.Step current, int done, int total) {
        if (current != step) {
            step = current;
            stepStarted = System.nanoTime();
            lastTenth = -1;
            out.println("[" + (current.ordinal() + 1) + "/" + VideoPipeline.Step.values().length + "] "
                    + current.label());
        }
        if (total <= 1) {
            return;
        }
        int tenth = done * 10 / total;
        if (tenth != lastTenth || done == total) {
            lastTenth = tenth;
            double elapsed = (System.nanoTime() - stepStarted) / 1e9;
            String eta = done > 0 && done < total
                    ? String.format(Locale.ROOT, ", noch ca. %.0f s", elapsed / done * (total - done)) : "";
            out.println(String.format(Locale.ROOT, "      %3d %%  (%d/%d%s)", done * 100 / total, done, total, eta));
        }
    }

    @Override
    public void info(String message) {
        out.println("      " + message);
    }

    double elapsedSeconds() {
        return (System.nanoTime() - started) / 1e9;
    }
}
