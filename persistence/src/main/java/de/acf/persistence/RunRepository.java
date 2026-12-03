package de.acf.persistence;

import java.nio.file.Path;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** Workflow-Läufe und ihre Schritte. */
public final class RunRepository {

    /**
     * Ein neuer Lauf.
     *
     * @param topic         Thema (nur bei {@link RunKind#TOPIC})
     * @param inputFile     Story-Datei (nur bei {@link RunKind#FILE})
     * @param outputDir     Ausgabeordner
     */
    public record NewRun(long projectId, RunKind kind, String topic, String genre, Integer targetSeconds,
                         Path inputFile, Path outputDir) {
    }

    public record RunRecord(long id, String project, RunKind kind, RunStatus status, String topic, String genre,
                            Integer targetSeconds, Path inputFile, Path outputDir, Instant startedAt,
                            Instant finishedAt, Long durationMs, String error) {
    }

    public record StepRecord(int position, String name, RunStatus status, Instant startedAt, Instant finishedAt,
                             Long durationMs, String error) {
    }

    private static final String SELECT_RUN = """
            SELECT r.*, p.name AS project FROM workflow_runs r JOIN projects p ON p.id = r.project_id""";

    private final Database db;

    public RunRepository(Database db) {
        this.db = db;
    }

    public long start(NewRun run, Instant now) {
        return db.insert("""
                        INSERT INTO workflow_runs (project_id, kind, status, topic, genre, target_seconds, input_file,
                                                   output_dir, started_at)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)""",
                run.projectId(), run.kind().dbValue(), RunStatus.RUNNING.dbValue(), run.topic(), run.genre(),
                run.targetSeconds(), absolute(run.inputFile()), absolute(run.outputDir()), now);
    }

    public void finish(long runId, Instant startedAt, RunStatus status, String error, Instant now) {
        db.update("UPDATE workflow_runs SET status = ?, error = ?, finished_at = ?, duration_ms = ? WHERE id = ?",
                status.dbValue(), error, now, Duration.between(startedAt, now).toMillis(), runId);
    }

    /** Legt einen Schritt mit Status „läuft“ an und liefert seine Kennung. */
    public long startStep(long runId, int position, String name, Instant now) {
        return db.insert("INSERT INTO run_steps (run_id, position, name, status, started_at) VALUES (?, ?, ?, ?, ?)",
                runId, position, name, RunStatus.RUNNING.dbValue(), now);
    }

    public void finishStep(long stepId, Instant startedAt, RunStatus status, String error, Instant now) {
        db.update("UPDATE run_steps SET status = ?, error = ?, finished_at = ?, duration_ms = ? WHERE id = ?",
                status.dbValue(), error, now, Duration.between(startedAt, now).toMillis(), stepId);
    }

    public Optional<RunRecord> find(long id) {
        return db.queryOne(SELECT_RUN + " WHERE r.id = ?", RunRepository::run, id);
    }

    /** Die neuesten Läufe zuerst. */
    public List<RunRecord> list(int limit) {
        return db.query(SELECT_RUN + " ORDER BY r.started_at DESC, r.id DESC LIMIT ?", RunRepository::run, limit);
    }

    public List<StepRecord> steps(long runId) {
        return db.query("SELECT * FROM run_steps WHERE run_id = ? ORDER BY position", rs -> new StepRecord(
                rs.getInt("position"), rs.getString("name"), RunStatus.fromDb(rs.getString("status")),
                Database.instantOrNull(rs, "started_at"), Database.instantOrNull(rs, "finished_at"),
                Database.longOrNull(rs, "duration_ms"), rs.getString("error")), runId);
    }

    private static RunRecord run(ResultSet rs) throws SQLException {
        return new RunRecord(rs.getLong("id"), rs.getString("project"), RunKind.fromDb(rs.getString("kind")),
                RunStatus.fromDb(rs.getString("status")), rs.getString("topic"), rs.getString("genre"),
                Database.intOrNull(rs, "target_seconds"), Database.pathOrNull(rs, "input_file"),
                Database.pathOrNull(rs, "output_dir"), Database.instantOrNull(rs, "started_at"),
                Database.instantOrNull(rs, "finished_at"), Database.longOrNull(rs, "duration_ms"),
                rs.getString("error"));
    }

    static Path absolute(Path path) {
        return path == null ? null : path.toAbsolutePath().normalize();
    }
}
