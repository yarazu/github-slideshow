-- Der Szenentitel ist im Story-Format optional (core: Scene.title). V1 verlangte ihn fälschlich;
-- SQLite kann NOT NULL nicht entfernen, deshalb wird die Tabelle neu angelegt.
CREATE TABLE scenes_neu (
    id         INTEGER PRIMARY KEY,
    story_id   INTEGER NOT NULL REFERENCES stories (id) ON DELETE CASCADE,
    position   INTEGER NOT NULL,
    number     INTEGER NOT NULL,
    beat       TEXT,
    title      TEXT,
    background TEXT    NOT NULL,
    camera     TEXT    NOT NULL,
    line_count INTEGER NOT NULL,
    UNIQUE (story_id, position)
);
INSERT INTO scenes_neu (id, story_id, position, number, beat, title, background, camera, line_count)
SELECT id, story_id, position, number, beat, title, background, camera, line_count FROM scenes;
DROP TABLE scenes;
ALTER TABLE scenes_neu RENAME TO scenes;
