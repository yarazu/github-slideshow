package de.acf.persistence;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DatabaseMigrationTest {

    /** Neueste Version unter src/main/resources/db/migration. */
    private static final String LATEST = "3";

    private static final List<String> TABLES = List.of("projects", "workflow_runs", "run_steps", "stories", "scenes",
            "characters", "story_characters", "videos", "api_calls");

    private static List<String> tables(Database db) {
        return db.query("SELECT name FROM sqlite_master WHERE type = 'table' ORDER BY name", rs -> rs.getString(1));
    }

    @Test
    void emptyDatabaseGetsTheFullSchema(@TempDir Path dir) {
        Path file = dir.resolve("neu/unterordner/acf.db");
        try (Database db = Database.open(file)) {
            assertThat(file).exists();
            assertThat(db.file()).isEqualTo(file.toAbsolutePath().normalize());
            assertThat(db.schemaVersion()).isEqualTo(LATEST);
            assertThat(tables(db)).containsAll(TABLES).contains("flyway_schema_history");
        }
    }

    @Test
    void reopeningAnExistingDatabaseKeepsDataAndRunsNothingTwice(@TempDir Path dir) {
        Path file = dir.resolve("acf.db");
        long id;
        try (Database db = Database.open(file)) {
            id = new ProjectRepository(db).idFor("Bestand", TestData.T0);
        }
        try (Database db = Database.open(file)) {
            assertThat(db.schemaVersion()).isEqualTo(LATEST);
            assertThat(new ProjectRepository(db).idFor("Bestand", TestData.T0)).isEqualTo(id);
            assertThat(db.query("SELECT COUNT(*) FROM flyway_schema_history WHERE success = 1",
                    rs -> rs.getInt(1))).containsExactly(Integer.parseInt(LATEST));
        }
    }

    @Test
    void aLaterMigrationIsAppliedToAnExistingDatabaseWithData(@TempDir Path dir) {
        Path file = dir.resolve("acf.db");
        try (Database db = Database.open(file)) {
            // Daten so einfügen, wie Meilenstein 3 sie geschrieben hat (aktuelle Repositories kennen neuere Spalten).
            long project = new ProjectRepository(db).idFor("Alt", TestData.T0);
            db.insert("INSERT INTO stories (project_id, source, title, language, word_count, line_count, json, "
                    + "created_at) VALUES (?, 'datei', 'Alt', 'de', 10, 8, '{}', ?)", project, TestData.T0);
            for (int i = 1; i <= 8; i++) {
                db.insert("INSERT INTO scenes (story_id, position, number, title, background, camera, line_count) "
                        + "VALUES (1, ?, ?, ?, 'wohnzimmer', 'static', 1)", i, i, "Szene " + i);
            }
            long character = db.insert("INSERT INTO characters (preset, first_used_at) VALUES ('max', ?)", TestData.T0);
            db.insert("INSERT INTO story_characters (story_id, character_id, role_id, display_name) "
                    + "VALUES (1, ?, 'max', 'Max')", character);
        }
        try (Database db = Database.open(file, Database.MIGRATIONS, "classpath:db/testmigration")) {
            assertThat(db.schemaVersion()).isEqualTo("900");
            assertThat(db.query("SELECT name, beschreibung FROM projects",
                    rs -> rs.getString(1) + "=" + rs.getString(2))).containsExactly("Alt=migriert");
            assertThat(db.query("SELECT COUNT(*) FROM scenes", rs -> rs.getInt(1))).containsExactly(8);
        }
    }

    @Test
    void aDatabaseFromMilestone3IsMigratedAndKeepsItsScenes(@TempDir Path dir) {
        Path file = dir.resolve("acf.db");
        // db/migration-v1-only enthält V1 byteweise wie in Meilenstein 3 (gleiche Prüfsumme).
        try (Database db = Database.open(file, "classpath:db/migration-v1-only")) {
            assertThat(db.schemaVersion()).isEqualTo("1");
            // Daten so einfügen, wie Meilenstein 3 sie geschrieben hat (aktuelle Repositories kennen neuere Spalten).
            long project = new ProjectRepository(db).idFor("Alt", TestData.T0);
            db.insert("INSERT INTO stories (project_id, source, title, language, word_count, line_count, json, "
                    + "created_at) VALUES (?, 'datei', 'Alt', 'de', 10, 8, '{}', ?)", project, TestData.T0);
            for (int i = 1; i <= 8; i++) {
                db.insert("INSERT INTO scenes (story_id, position, number, title, background, camera, line_count) "
                        + "VALUES (1, ?, ?, ?, 'wohnzimmer', 'static', 1)", i, i, "Szene " + i);
            }
            long character = db.insert("INSERT INTO characters (preset, first_used_at) VALUES ('max', ?)", TestData.T0);
            db.insert("INSERT INTO story_characters (story_id, character_id, role_id, display_name) "
                    + "VALUES (1, ?, 'max', 'Max')", character);
        }
        try (Database db = Database.open(file)) {
            assertThat(db.schemaVersion()).isEqualTo(LATEST);
            assertThat(db.query("SELECT COUNT(*) FROM scenes WHERE title IS NOT NULL", rs -> rs.getInt(1)))
                    .containsExactly(8);
            db.update("INSERT INTO scenes (story_id, position, number, title, background, camera, line_count) "
                    + "VALUES (1, 99, 99, NULL, 'wohnzimmer', 'static', 1)");
            assertThat(new StoryRepository(db).characters(1)).singleElement()
                    .satisfies(c -> assertThat(c.presetVersion()).isNull());
            db.update("DELETE FROM stories WHERE id = 1");
            assertThat(db.query("SELECT COUNT(*) FROM scenes", rs -> rs.getInt(1)))
                    .as("ON DELETE CASCADE gilt auch nach dem Neuaufbau").containsExactly(0);
        }
    }

    @Test
    void foreignKeysAreEnforced(@TempDir Path dir) {
        try (Database db = Database.open(dir.resolve("acf.db"))) {
            VideoRepository videos = new VideoRepository(db);
            assertThatThrownBy(() -> videos.save(new VideoRepository.NewVideo(null, 999, dir.resolve("v.mp4"), null,
                    60, 1080, 1920, 30, 1, true, "x"), TestData.T0))
                    .isInstanceOf(PersistenceException.class).hasMessageContaining("FOREIGN KEY");
        }
    }

    @Test
    void aFileThatIsNoDatabaseGivesAClearError(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("kaputt.db");
        Files.writeString(file, "Das ist keine SQLite-Datenbank, sondern Text. ".repeat(50));
        assertThatThrownBy(() -> Database.open(file)).isInstanceOf(PersistenceException.class)
                .hasMessageContaining("kaputt.db").hasMessageContaining("konnte nicht eingerichtet werden");
    }
}
