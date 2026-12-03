package de.acf.persistence;

import java.nio.file.Path;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** Erzeugte Videos. Pfade werden absolut gespeichert. */
public final class VideoRepository {

    public record NewVideo(Long runId, long storyId, Path path, Path subtitles, double durationSeconds, int width,
                           int height, int fps, long sizeBytes, boolean qaPassed, String label) {
    }

    /**
     * Ein Video mit Titel und Thema der Story und dem Projektnamen.
     *
     * @param replacedAt Zeitpunkt, zu dem ein späteres Video dieselbe Datei überschrieben hat ({@code null} = aktuell)
     */
    public record VideoRecord(long id, Long runId, long storyId, String project, String title, String topic,
                              Path path, Path subtitles, double durationSeconds, int width, int height, int fps,
                              long sizeBytes, boolean qaPassed, String label, Instant createdAt, Instant replacedAt) {

        public boolean replaced() {
            return replacedAt != null;
        }
    }

    private static final String SELECT_VIDEO = """
            SELECT v.*, s.title, s.topic, p.name AS project FROM videos v
            JOIN stories s ON s.id = v.story_id JOIN projects p ON p.id = s.project_id""";

    private final Database db;

    public VideoRepository(Database db) {
        this.db = db;
    }

    /**
     * Speichert ein neues Video. Frühere Einträge mit derselben Datei werden als überschrieben
     * markiert, weil die Pipeline die Datei ersetzt hat.
     */
    public long save(NewVideo video, Instant now) {
        Path path = RunRepository.absolute(video.path());
        return db.transaction(() -> {
            db.update("UPDATE videos SET replaced_at = ? WHERE path = ? AND replaced_at IS NULL", now, path);
            return db.insert("""
                        INSERT INTO videos (run_id, story_id, path, subtitles_path, duration_seconds, width, height, fps,
                                            size_bytes, qa_passed, label, created_at)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""",
                    video.runId(), video.storyId(), path, RunRepository.absolute(video.subtitles()),
                    video.durationSeconds(), video.width(), video.height(), video.fps(), video.sizeBytes(),
                    video.qaPassed(), video.label(), now);
        });
    }

    /**
     * Die neuesten Videos zuerst.
     *
     * @param project nur dieses Projekt ({@code null} = alle)
     */
    public List<VideoRecord> list(String project, int limit) {
        if (project == null) {
            return db.query(SELECT_VIDEO + " ORDER BY v.created_at DESC, v.id DESC LIMIT ?", VideoRepository::video,
                    limit);
        }
        return db.query(SELECT_VIDEO + " WHERE p.name = ? ORDER BY v.created_at DESC, v.id DESC LIMIT ?",
                VideoRepository::video, project.strip(), limit);
    }

    public Optional<VideoRecord> find(long id) {
        return db.queryOne(SELECT_VIDEO + " WHERE v.id = ?", VideoRepository::video, id);
    }

    public List<VideoRecord> forRun(long runId) {
        return db.query(SELECT_VIDEO + " WHERE v.run_id = ? ORDER BY v.id", VideoRepository::video, runId);
    }

    /** Entfernt den Datenbank-Eintrag (nicht die Datei). @return {@code true}, wenn es ihn gab */
    public boolean delete(long id) {
        return db.update("DELETE FROM videos WHERE id = ?", id) > 0;
    }

    private static VideoRecord video(ResultSet rs) throws SQLException {
        return new VideoRecord(rs.getLong("id"), Database.longOrNull(rs, "run_id"), rs.getLong("story_id"),
                rs.getString("project"), rs.getString("title"), rs.getString("topic"), Database.pathOrNull(rs, "path"),
                Database.pathOrNull(rs, "subtitles_path"), rs.getDouble("duration_seconds"), rs.getInt("width"),
                rs.getInt("height"), rs.getInt("fps"), rs.getLong("size_bytes"), rs.getInt("qa_passed") == 1,
                rs.getString("label"), Database.instantOrNull(rs, "created_at"),
                Database.instantOrNull(rs, "replaced_at"));
    }
}
