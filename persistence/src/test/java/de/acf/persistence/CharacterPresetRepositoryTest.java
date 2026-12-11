package de.acf.persistence;

import de.acf.core.AcfException;
import de.acf.core.character.CharacterPreset;
import de.acf.core.character.CharacterPresets;
import de.acf.core.character.HairStyle;
import de.acf.core.json.StoryJson;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CharacterPresetRepositoryTest {

    @TempDir
    Path dir;
    private Database db;
    private CharacterPresetRepository repo;
    private final Instant now = Instant.parse("2026-12-11T10:00:00Z");

    @BeforeEach
    void open() {
        db = Database.open(dir.resolve("acf.db"));
        repo = new CharacterPresetRepository(db);
    }

    @AfterEach
    void close() {
        db.close();
    }

    private static CharacterPreset lena() {
        return CharacterPresets.builtIn("max").copyAs("lena", "Lena");
    }

    @Test
    void savingCreatesVersionOneAndEveryChangeTheNextVersion() {
        CharacterPreset first = repo.save(lena(), CharacterPresetRepository.Origin.STUDIO, now);
        assertThat(first.presetVersion()).isEqualTo(1);
        CharacterPreset changed = new CharacterPreset(2, 1, "lena", "Lena Berg", "human", "", "mutig", "kerstin",
                "#FFD166", 1, 7, first.body(), first.age(), HairStyle.LONG, first.top(), first.bottom(),
                first.colors());
        CharacterPreset second = repo.save(changed, CharacterPresetRepository.Origin.STUDIO, now.plusSeconds(5));
        assertThat(second.presetVersion()).isEqualTo(2);

        CharacterPresetRepository.StoredPreset stored = repo.find("lena").orElseThrow();
        assertThat(stored.preset()).isEqualTo(second);
        assertThat(stored.origin()).isEqualTo(CharacterPresetRepository.Origin.STUDIO);
        assertThat(stored.createdAt()).isEqualTo(now);
        assertThat(stored.updatedAt()).isEqualTo(now.plusSeconds(5));
        assertThat(repo.library().get("lena").hairStyle()).isEqualTo(HairStyle.LONG);
        assertThat(repo.library().find("max")).isPresent();
    }

    @Test
    void builtInFiguresCannotBeOverwrittenAndInvalidOnesAreRejected() {
        assertThatThrownBy(() -> repo.save(CharacterPresets.builtIn("max"), CharacterPresetRepository.Origin.STUDIO,
                now)).isInstanceOf(AcfException.class).hasMessageContaining("duplizieren");
        CharacterPreset invalid = lena().copyAs("ohne-name", " ");
        assertThatThrownBy(() -> repo.save(invalid, CharacterPresetRepository.Origin.STUDIO, now))
                .isInstanceOf(AcfException.class).hasMessageContaining("Name fehlt");
        assertThat(repo.list()).isEmpty();
    }

    @Test
    void deleteAndUsageCount() throws Exception {
        repo.save(lena(), CharacterPresetRepository.Origin.AI, now);
        long project = new ProjectRepository(db).idFor(ProjectRepository.DEFAULT, now);
        String json = """
                {"schemaVersion": 1, "title": "T", "language": "de",
                 "characters": [{"id": "l", "name": "Lena", "preset": "lena"}],
                 "scenes": [{"number": 1, "background": "wohnzimmer", "characters": [{"id": "l", "position": 0.5}],
                             "lines": [{"speaker": "l", "text": "Hallo."}]}]}
                """;
        long story = new StoryRepository(db).save(project, null, StorySource.FILE, null, StoryJson.parse(json), json,
                null, now, id -> repo.find(id).map(p -> p.preset().presetVersion()).orElse(null));
        assertThat(new StoryRepository(db).characters(story)).singleElement()
                .satisfies(c -> assertThat(c.presetVersion()).isEqualTo(1));
        assertThat(repo.storyCount("lena")).isEqualTo(1);
        assertThat(repo.delete("lena")).isTrue();
        assertThat(repo.delete("lena")).isFalse();
        assertThat(repo.list()).isEmpty();
    }
}
