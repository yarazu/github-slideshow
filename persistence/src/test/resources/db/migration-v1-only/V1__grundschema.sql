-- Grundschema von AI Content Factory Pro (Meilenstein 3).
-- Zeitpunkte als ISO-8601-Text in UTC (z. B. 2026-12-03T14:02:11.123Z), Dauern in Millisekunden.
-- Statuswerte und Arten sind deutsche Kennungen ohne Umlaute; die Anzeige übersetzt sie.

CREATE TABLE projects (
    id         INTEGER PRIMARY KEY,
    name       TEXT    NOT NULL UNIQUE,
    created_at TEXT    NOT NULL
);

-- Ein Durchlauf eines Workflows: Video aus Story-Datei ('datei') oder aus Thema ('thema').
CREATE TABLE workflow_runs (
    id             INTEGER PRIMARY KEY,
    project_id     INTEGER NOT NULL REFERENCES projects (id),
    kind           TEXT    NOT NULL CHECK (kind IN ('datei', 'thema')),
    status         TEXT    NOT NULL CHECK (status IN ('laeuft', 'erfolgreich', 'qa_fehlgeschlagen',
                                                      'fehlgeschlagen', 'abgebrochen')),
    topic          TEXT,
    genre          TEXT,
    target_seconds INTEGER,
    input_file     TEXT,
    output_dir     TEXT    NOT NULL,
    started_at     TEXT    NOT NULL,
    finished_at    TEXT,
    duration_ms    INTEGER,
    error          TEXT
);
CREATE INDEX workflow_runs_started ON workflow_runs (started_at);

-- Die Schritte eines Laufs in Reihenfolge (z. B. Story-Entwurf, Sprachausgabe, Bilder rendern, QA-Prüfung).
CREATE TABLE run_steps (
    id          INTEGER PRIMARY KEY,
    run_id      INTEGER NOT NULL REFERENCES workflow_runs (id) ON DELETE CASCADE,
    position    INTEGER NOT NULL,
    name        TEXT    NOT NULL,
    status      TEXT    NOT NULL CHECK (status IN ('laeuft', 'erfolgreich', 'fehlgeschlagen', 'abgebrochen')),
    started_at  TEXT    NOT NULL,
    finished_at TEXT,
    duration_ms INTEGER,
    error       TEXT,
    UNIQUE (run_id, position)
);

-- Eine verwendete Story. topic/topic_normalized nur bei KI-Stories (Grundlage der Dublettenprüfung).
CREATE TABLE stories (
    id               INTEGER PRIMARY KEY,
    project_id       INTEGER NOT NULL REFERENCES projects (id),
    run_id           INTEGER REFERENCES workflow_runs (id) ON DELETE SET NULL,
    source           TEXT    NOT NULL CHECK (source IN ('ki', 'datei', 'beispiel')),
    topic            TEXT,
    topic_normalized TEXT,
    title            TEXT    NOT NULL,
    genre            TEXT,
    language         TEXT    NOT NULL,
    logline          TEXT,
    word_count       INTEGER NOT NULL,
    line_count       INTEGER NOT NULL,
    measured_seconds REAL,
    json             TEXT    NOT NULL,
    created_at       TEXT    NOT NULL
);
CREATE INDEX stories_topic ON stories (source, created_at);

CREATE TABLE scenes (
    id         INTEGER PRIMARY KEY,
    story_id   INTEGER NOT NULL REFERENCES stories (id) ON DELETE CASCADE,
    position   INTEGER NOT NULL,
    number     INTEGER NOT NULL,
    beat       TEXT,
    title      TEXT    NOT NULL,
    background TEXT    NOT NULL,
    camera     TEXT    NOT NULL,
    line_count INTEGER NOT NULL,
    UNIQUE (story_id, position)
);

-- Figuren-Presets, die schon einmal verwendet wurden (Charakterhistorie).
CREATE TABLE characters (
    id            INTEGER PRIMARY KEY,
    preset        TEXT    NOT NULL UNIQUE,
    first_used_at TEXT    NOT NULL
);

-- Welche Figur in welcher Story mit welcher Rolle/welchem Namen vorkam.
CREATE TABLE story_characters (
    story_id     INTEGER NOT NULL REFERENCES stories (id) ON DELETE CASCADE,
    character_id INTEGER NOT NULL REFERENCES characters (id),
    role_id      TEXT    NOT NULL,
    display_name TEXT    NOT NULL,
    PRIMARY KEY (story_id, role_id)
);

CREATE TABLE videos (
    id               INTEGER PRIMARY KEY,
    run_id           INTEGER REFERENCES workflow_runs (id) ON DELETE SET NULL,
    story_id         INTEGER NOT NULL REFERENCES stories (id),
    path             TEXT    NOT NULL,
    subtitles_path   TEXT,
    duration_seconds REAL    NOT NULL,
    width            INTEGER NOT NULL,
    height           INTEGER NOT NULL,
    fps              INTEGER NOT NULL,
    size_bytes       INTEGER NOT NULL,
    qa_passed        INTEGER NOT NULL CHECK (qa_passed IN (0, 1)),
    label            TEXT    NOT NULL,
    created_at       TEXT    NOT NULL,
    -- gesetzt, sobald ein späteres Video dieselbe Datei überschrieben hat
    replaced_at      TEXT
);
CREATE INDEX videos_created ON videos (created_at);
CREATE INDEX videos_path ON videos (path);

-- Jeder Aufruf eines KI-Anbieters mit Verbrauch und Kosten (ohne Inhalte).
-- characters ist für Anbieter gedacht, die nach Zeichen abrechnen (Cloud-TTS, Meilenstein 7).
CREATE TABLE api_calls (
    id                 INTEGER PRIMARY KEY,
    run_id             INTEGER REFERENCES workflow_runs (id) ON DELETE CASCADE,
    provider           TEXT    NOT NULL,
    model              TEXT    NOT NULL,
    purpose            TEXT    NOT NULL,
    input_tokens       INTEGER NOT NULL DEFAULT 0,
    output_tokens      INTEGER NOT NULL DEFAULT 0,
    cache_write_tokens INTEGER NOT NULL DEFAULT 0,
    cache_read_tokens  INTEGER NOT NULL DEFAULT 0,
    characters         INTEGER,
    seconds            REAL    NOT NULL,
    cost               REAL,
    currency           TEXT,
    created_at         TEXT    NOT NULL
);
CREATE INDEX api_calls_run ON api_calls (run_id);
