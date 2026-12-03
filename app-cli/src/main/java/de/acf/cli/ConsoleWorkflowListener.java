package de.acf.cli;

import de.acf.ai.cost.CostLedger;
import de.acf.ai.story.StoryGenerator;
import de.acf.persistence.TopicCheck;
import de.acf.render.VideoPipeline;
import de.acf.render.workflow.VideoWorkflow;

import java.io.PrintStream;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

/** Gibt die Ereignisse eines {@link VideoWorkflow}-Laufs zeilenweise auf der Konsole aus. */
final class ConsoleWorkflowListener implements VideoWorkflow.Listener {

    private final PrintStream out;
    private final ConsoleProgress progress;
    private int aiStep;
    private int lastQuarter = -1;

    ConsoleWorkflowListener(PrintStream out) {
        this.out = out;
        this.progress = new ConsoleProgress(out);
    }

    @Override
    public void progress(VideoPipeline.Step step, int done, int total) {
        progress.progress(step, done, total);
    }

    @Override
    public void info(String message) {
        out.println("      " + message);
    }

    @Override
    public void duplicates(List<TopicCheck.Match> matches, boolean proceeding) {
        out.println("ÄHNLICHES THEMA: Zu diesem Thema gibt es schon " + matches.size() + " Story/Storys:");
        for (TopicCheck.Match match : matches.subList(0, Math.min(5, matches.size()))) {
            out.println(String.format(Locale.ROOT, "  - \"%s\" (%s, Story %d vom %s)", match.topic(),
                    match.exact() ? "gleiches Thema" : String.format(Locale.ROOT, "Ähnlichkeit %.0f %%",
                            match.similarity() * 100), match.storyId(), Formats.dateTime(match.createdAt())));
        }
        if (matches.size() > 5) {
            out.println("  … und " + (matches.size() - 5) + " weitere");
        }
        if (proceeding) {
            out.println("--trotzdem gesetzt: Das Thema wird erneut umgesetzt.");
        } else {
            out.println("Es wurde nichts erzeugt und nichts an Claude gesendet. Anderes Thema wählen oder "
                    + "mit --trotzdem bewusst erneut erzeugen (Schwellwert ändern: --aehnlichkeit).");
        }
        out.println();
    }

    @Override
    public void history(List<String> avoidTopics) {
        out.println("Verlauf:     " + (avoidTopics.isEmpty() ? "keine früheren Themen"
                : avoidTopics.size() + " frühere(s) Thema/Themen als „nicht wiederholen“ im Prompt"));
        out.println();
    }

    @Override
    public void aiStep(String label) {
        out.println("[KI " + (++aiStep) + "] " + label);
        lastQuarter = -1;
    }

    @Override
    public void speechProgress(int done, int total) {
        if (total <= 1) {
            return;
        }
        int quarter = done * 4 / total;
        if (quarter != lastQuarter) {
            lastQuarter = quarter;
            out.println(String.format(Locale.ROOT, "      Sprachausgabe %3d %% (%d/%d Zeilen)",
                    done * 100 / total, done, total));
        }
    }

    @Override
    public void storyReady(StoryGenerator.Result result, Path storyFile) {
        out.println();
        out.println("Story gespeichert: " + storyFile);
        out.println(String.format(Locale.ROOT, "Gemessene Länge: %.1f s (%s, %d Korrekturrunde(n))",
                result.measuredSeconds(), result.withinTolerance() ? "in der Toleranz" : "außerhalb der Toleranz",
                result.versions().size() - 1));
    }

    @Override
    public void costs(CostLedger ledger) {
        out.println();
        out.print(ledger.toText());
    }

    @Override
    public void renderStarting(Path storyFile) {
        if (aiStep > 0) {
            out.println();
            out.println("Rendere das Video …");
        }
    }
}
