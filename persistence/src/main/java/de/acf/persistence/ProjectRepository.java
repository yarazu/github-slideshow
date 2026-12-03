package de.acf.persistence;

import java.time.Instant;

/** Projekte: jeder Lauf, jede Story gehört zu einem Projekt (Standard: {@value #DEFAULT}). */
public final class ProjectRepository {

    public static final String DEFAULT = "Standard";
    static final int MAX_NAME = 100;

    private final Database db;

    public ProjectRepository(Database db) {
        this.db = db;
    }

    /** Kennung des Projekts mit diesem Namen; legt es an, wenn es noch nicht existiert. */
    public long idFor(String name, Instant now) {
        String clean = name == null ? "" : name.strip();
        if (clean.isEmpty()) {
            throw new IllegalArgumentException("Der Projektname darf nicht leer sein.");
        }
        if (clean.length() > MAX_NAME) {
            throw new IllegalArgumentException("Der Projektname ist zu lang (höchstens " + MAX_NAME + " Zeichen).");
        }
        return db.transaction(() -> db.queryOne("SELECT id FROM projects WHERE name = ?", rs -> rs.getLong(1), clean)
                .orElseGet(() -> db.insert("INSERT INTO projects (name, created_at) VALUES (?, ?)", clean, now)));
    }
}
