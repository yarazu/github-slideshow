package de.acf.persistence;

import java.time.Clock;
import java.time.Instant;

/**
 * Protokolliert einen laufenden Workflow Schritt für Schritt in der Datenbank. Jeder Aufruf
 * von {@link #step} schließt den vorigen Schritt als erfolgreich ab und beginnt den nächsten;
 * {@link #finish} schließt den offenen Schritt passend zum Ergebnis und den Lauf selbst.
 * So ist ein Lauf auch nach einem Absturz bis zum letzten begonnenen Schritt nachvollziehbar.
 */
public final class RunJournal {

    private final RunRepository runs;
    private final Clock clock;
    private final long runId;
    private final Instant started;
    private int position;
    private long openStep = -1;
    private Instant openStepStarted;
    private boolean finished;

    private RunJournal(RunRepository runs, Clock clock, long runId, Instant started) {
        this.runs = runs;
        this.clock = clock;
        this.runId = runId;
        this.started = started;
    }

    public static RunJournal start(RunRepository runs, RunRepository.NewRun run, Clock clock) {
        Instant now = clock.instant();
        return new RunJournal(runs, clock, runs.start(run, now), now);
    }

    public long runId() {
        return runId;
    }

    /** Beginnt einen neuen Schritt; der vorige gilt damit als erfolgreich. */
    public synchronized void step(String name) {
        if (finished) {
            throw new IllegalStateException("Lauf " + runId + " ist bereits abgeschlossen.");
        }
        closeStep(RunStatus.SUCCEEDED, null);
        openStepStarted = clock.instant();
        openStep = runs.startStep(runId, ++position, name, openStepStarted);
    }

    /**
     * Schließt den Lauf ab. Der offene Schritt wird bei Erfolg als erfolgreich, sonst als
     * fehlgeschlagen bzw. abgebrochen mit der Fehlermeldung abgeschlossen. Weitere Aufrufe
     * werden ignoriert.
     */
    public synchronized void finish(RunStatus status, String error) {
        if (finished) {
            return;
        }
        if (status == RunStatus.RUNNING) {
            throw new IllegalArgumentException("Ein Lauf kann nicht mit Status 'läuft' abgeschlossen werden.");
        }
        RunStatus stepStatus = switch (status) {
            case SUCCEEDED -> RunStatus.SUCCEEDED;
            case CANCELLED -> RunStatus.CANCELLED;
            default -> RunStatus.FAILED;
        };
        closeStep(stepStatus, stepStatus == RunStatus.SUCCEEDED ? null : error);
        runs.finish(runId, started, status, error, clock.instant());
        finished = true;
    }

    private void closeStep(RunStatus status, String error) {
        if (openStep >= 0) {
            runs.finishStep(openStep, openStepStarted, status, error, clock.instant());
            openStep = -1;
        }
    }
}
