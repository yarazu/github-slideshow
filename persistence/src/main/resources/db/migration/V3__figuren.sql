-- Meilenstein 5: Figuren aus dem Character Studio bzw. vom Character Director.
-- Mitgelieferte Figuren (Max, NOVA) stehen nicht hier, sondern im Programm.
CREATE TABLE character_presets (
    preset_id      TEXT    PRIMARY KEY,
    name           TEXT    NOT NULL,
    preset_version INTEGER NOT NULL CHECK (preset_version >= 1),
    json           TEXT    NOT NULL,
    origin         TEXT    NOT NULL CHECK (origin IN ('studio', 'ki')),
    created_at     TEXT    NOT NULL,
    updated_at     TEXT    NOT NULL
);

-- Mit welcher Version einer Figur eine Story erzeugt wurde (vorher unbekannt: NULL).
ALTER TABLE story_characters ADD COLUMN preset_version INTEGER;
