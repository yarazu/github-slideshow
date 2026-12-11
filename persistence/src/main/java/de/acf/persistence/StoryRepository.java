package de.acf.persistence;

import de.acf.core.json.AcfJson;
import de.acf.core.story.CastMember;
import de.acf.core.story.Scene;
import de.acf.core.story.Story;
import de.acf.core.topic.TopicSimilarity;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** Stories mit Szenen und verwendeten Figuren. */
public final class StoryRepository {

    public record StoryRecord(long id, Long runId, StorySource source, String topic, String title, String genre,
                              String language, String logline, int sceneCount, int lineCount, int wordCount,
                              Double measuredSeconds, Instant createdAt) {
    }

    /** Eine Figur in einer Story: Rolle (Kennung in der Story), Anzeigename und Preset. */
    public record CharacterUse(String roleId, String displayName, String preset, Integer presetVersion) {
    }

    /** Ein bereits mit KI umgesetztes Thema. */
    public record TopicEntry(long storyId, String topic, String normalized, Instant createdAt) {
    }

    private static final String SELECT_STORY = """
            SELECT s.*, (SELECT COUNT(*) FROM scenes c WHERE c.story_id = s.id) AS scene_count FROM stories s""";

    private final Database db;

    public StoryRepository(Database db) {
        this.db = db;
    }

    /**
     * Speichert eine Story mit Szenen und Figuren in einer Transaktion.
     *
     * @param topic           Thema, aus dem die Story erzeugt wurde (nur bei {@link StorySource#AI}, sonst {@code null})
     * @param json            Story im JSON-Format
     * @param measuredSeconds gemessene Länge nach der Sprachausgabe (falls bekannt)
     */
    public long save(long projectId, Long runId, StorySource source, String topic, Story story, String json,
                     Double measuredSeconds, Instant now) {
        return save(projectId, runId, source, topic, story, json, measuredSeconds, now, preset -> null);
    }

    /**
     * Wie oben; {@code presetVersions} liefert die verwendete Version jeder Figur
     * ({@code null}, wenn unbekannt).
     */
    public long save(long projectId, Long runId, StorySource source, String topic, Story story, String json,
                     Double measuredSeconds, Instant now,
                     java.util.function.Function<String, Integer> presetVersions) {
        String cleanTopic = topic == null || topic.isBlank() ? null : topic.strip();
        return db.transaction(() -> {
            long id = db.insert("""
                            INSERT INTO stories (project_id, run_id, source, topic, topic_normalized, title, genre,
                                                 language, logline, word_count, line_count, measured_seconds, json,
                                                 created_at)
                            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""",
                    projectId, runId, source.dbValue(), cleanTopic,
                    cleanTopic == null ? null : TopicSimilarity.normalize(cleanTopic), story.title(), story.genre(),
                    story.language(), story.logline(), story.wordCount(), story.lineCount(), measuredSeconds, json, now);
            int position = 0;
            for (Scene scene : story.scenes()) {
                db.insert("""
                                INSERT INTO scenes (story_id, position, number, beat, title, background, camera, line_count)
                                VALUES (?, ?, ?, ?, ?, ?, ?, ?)""",
                        id, ++position, scene.number(), scene.beat() == null ? null : jsonName(scene.beat()),
                        scene.title(), scene.background(), jsonName(scene.camera()), scene.lines().size());
            }
            for (CastMember member : story.characters()) {
                long characterId = db.queryOne("SELECT id FROM characters WHERE preset = ?", rs -> rs.getLong(1),
                                member.preset())
                        .orElseGet(() -> db.insert("INSERT INTO characters (preset, first_used_at) VALUES (?, ?)",
                                member.preset(), now));
                db.insert("INSERT INTO story_characters (story_id, character_id, role_id, display_name, "
                                + "preset_version) VALUES (?, ?, ?, ?, ?)", id, characterId, member.id(), member.name(),
                        presetVersions.apply(member.preset()));
            }
            return id;
        });
    }

    public Optional<StoryRecord> find(long id) {
        return db.queryOne(SELECT_STORY + " WHERE s.id = ?", StoryRepository::story, id);
    }

    public List<StoryRecord> forRun(long runId) {
        return db.query(SELECT_STORY + " WHERE s.run_id = ? ORDER BY s.id", StoryRepository::story, runId);
    }

    /** Die Story im JSON-Format, wie sie verwendet wurde. */
    public Optional<String> json(long id) {
        return db.queryOne("SELECT json FROM stories WHERE id = ?", rs -> rs.getString(1), id);
    }

    public List<CharacterUse> characters(long storyId) {
        return db.query("""
                SELECT sc.role_id, sc.display_name, c.preset, sc.preset_version FROM story_characters sc
                JOIN characters c ON c.id = sc.character_id WHERE sc.story_id = ? ORDER BY sc.role_id""",
                rs -> new CharacterUse(rs.getString(1), rs.getString(2), rs.getString(3),
                        (Integer) rs.getObject(4)), storyId);
    }

    /** Alle mit KI umgesetzten Themen, die neuesten zuerst. */
    public List<TopicEntry> topics() {
        return db.query("""
                SELECT id, topic, topic_normalized, created_at FROM stories
                WHERE source = ? AND topic IS NOT NULL ORDER BY created_at DESC, id DESC""",
                rs -> new TopicEntry(rs.getLong(1), rs.getString(2), rs.getString(3),
                        Instant.parse(rs.getString(4))), StorySource.AI.dbValue());
    }

    /** Schreibweise eines Aufzählungswerts wie im Story-JSON, z. B. "push-in". */
    private static String jsonName(Enum<?> value) {
        String json = AcfJson.write(value);
        return json.substring(1, json.length() - 1);
    }

    private static StoryRecord story(ResultSet rs) throws SQLException {
        return new StoryRecord(rs.getLong("id"), Database.longOrNull(rs, "run_id"),
                StorySource.fromDb(rs.getString("source")), rs.getString("topic"), rs.getString("title"),
                rs.getString("genre"), rs.getString("language"), rs.getString("logline"), rs.getInt("scene_count"),
                rs.getInt("line_count"), rs.getInt("word_count"), Database.doubleOrNull(rs, "measured_seconds"),
                Database.instantOrNull(rs, "created_at"));
    }
}
