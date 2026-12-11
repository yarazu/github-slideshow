package de.acf.persistence;

import de.acf.core.AcfException;
import de.acf.core.character.CharacterLibrary;
import de.acf.core.character.CharacterPreset;
import de.acf.core.character.CharacterPresets;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Eigene Figuren (Character Studio und Character Director). Jede gespeicherte Änderung erhöht
 * die Version der Figur. Mitgelieferte Figuren liegen nicht in der Datenbank.
 */
public final class CharacterPresetRepository {

    /** Wer eine Figur angelegt hat. */
    public enum Origin {
        STUDIO("studio", "Character Studio"), AI("ki", "von Claude angelegt");

        private final String dbValue;
        private final String label;

        Origin(String dbValue, String label) {
            this.dbValue = dbValue;
            this.label = label;
        }

        public String label() {
            return label;
        }

        static Origin fromDb(String value) {
            for (Origin origin : values()) {
                if (origin.dbValue.equals(value)) {
                    return origin;
                }
            }
            throw new PersistenceException("Unbekannte Herkunft einer Figur: " + value);
        }
    }

    /** Eine gespeicherte Figur. */
    public record StoredPreset(CharacterPreset preset, Origin origin, Instant createdAt, Instant updatedAt) {
    }

    private final Database db;

    public CharacterPresetRepository(Database db) {
        this.db = db;
    }

    /** Alle eigenen Figuren, nach Namen sortiert. */
    public List<StoredPreset> list() {
        return db.query("SELECT * FROM character_presets ORDER BY name COLLATE NOCASE, preset_id",
                rs -> stored(rs.getString("preset_id"), rs.getString("json"), rs.getString("origin"),
                        rs.getString("created_at"), rs.getString("updated_at")));
    }

    public Optional<StoredPreset> find(String id) {
        return db.queryOne("SELECT * FROM character_presets WHERE preset_id = ?",
                rs -> stored(rs.getString("preset_id"), rs.getString("json"), rs.getString("origin"),
                        rs.getString("created_at"), rs.getString("updated_at")), id);
    }

    /** Mitgelieferte und eigene Figuren zusammen. */
    public CharacterLibrary library() {
        return CharacterLibrary.of(list().stream().map(StoredPreset::preset).toList());
    }

    /**
     * Speichert eine Figur. Neue Figuren bekommen Version 1, geänderte die nächste Version.
     *
     * @return die gespeicherte Figur mit ihrer Version
     * @throws AcfException wenn die Figur ungültig ist oder eine mitgelieferte Kennung verwendet
     */
    public CharacterPreset save(CharacterPreset preset, Origin origin, Instant now) {
        if (CharacterPresets.BUILT_IN.contains(preset.id())) {
            throw new AcfException("Die mitgelieferte Figur '" + preset.id() + "' kann nicht überschrieben werden. "
                    + "Bitte duplizieren.");
        }
        return db.transaction(() -> {
            Optional<Integer> current = db.queryOne("SELECT preset_version FROM character_presets WHERE preset_id = ?",
                    rs -> rs.getInt(1), preset.id());
            CharacterPreset versioned = CharacterPresets.validated(preset.withVersion(current.map(v -> v + 1)
                    .orElse(1)));
            String json = CharacterPresets.toJson(versioned);
            if (current.isPresent()) {
                db.update("UPDATE character_presets SET name = ?, preset_version = ?, json = ?, updated_at = ? "
                        + "WHERE preset_id = ?", versioned.name(), versioned.presetVersion(), json, now, preset.id());
            } else {
                db.insert("INSERT INTO character_presets (preset_id, name, preset_version, json, origin, created_at, "
                                + "updated_at) VALUES (?, ?, ?, ?, ?, ?, ?)", versioned.id(), versioned.name(),
                        versioned.presetVersion(), json, origin.dbValue, now, now);
            }
            return versioned;
        });
    }

    /** @return {@code true}, wenn eine Figur gelöscht wurde */
    public boolean delete(String id) {
        return db.update("DELETE FROM character_presets WHERE preset_id = ?", id) > 0;
    }

    /** In wie vielen gespeicherten Storys die Figur vorkommt. */
    public int storyCount(String id) {
        return db.queryOne("""
                SELECT COUNT(DISTINCT sc.story_id) FROM story_characters sc
                JOIN characters c ON c.id = sc.character_id WHERE c.preset = ?""", rs -> rs.getInt(1), id).orElse(0);
    }

    private static StoredPreset stored(String id, String json, String origin, String created, String updated) {
        CharacterPreset preset;
        try {
            preset = CharacterPresets.parse(json, "Figur '" + id + "' in der Datenbank");
        } catch (AcfException e) {
            throw new PersistenceException(e.getMessage(), e);
        }
        return new StoredPreset(preset, Origin.fromDb(origin), Instant.parse(created), Instant.parse(updated));
    }
}
