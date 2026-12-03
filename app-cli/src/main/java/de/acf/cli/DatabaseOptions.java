package de.acf.cli;

import de.acf.persistence.Database;
import picocli.CommandLine.Option;

import java.nio.file.Path;

/** Ort der Verlaufsdatenbank (gemeinsam für alle Befehle, die Läufe speichern oder anzeigen). */
final class DatabaseOptions {

    /** Umgebungsvariable für einen anderen Ort der Datenbank. */
    static final String ENV = "ACF_DB";

    @Option(names = "--datenbank", paramLabel = "DATEI",
            description = "SQLite-Datenbank mit dem Verlauf (sonst " + ENV + " oder daten/acf.db)")
    Path file;

    Path resolve(CliContext context) {
        if (file != null) {
            return file;
        }
        String env = context.environment().get(ENV);
        return env != null && !env.isBlank() ? Path.of(env.strip()) : Database.DEFAULT_FILE;
    }

    /** Öffnet die Datenbank und bringt das Schema auf den neuesten Stand. */
    Database open(CliContext context) {
        return Database.open(resolve(context));
    }
}
