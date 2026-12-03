package de.acf.persistence;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.FlywayException;
import org.flywaydb.core.api.output.MigrateResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.sqlite.SQLiteConfig;
import org.sqlite.SQLiteDataSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Die lokale SQLite-Datenbank. Beim Öffnen werden alle Flyway-Migrationen aus
 * {@code db/migration} ausgeführt (leere Datei → volles Schema, bestehende Datei → nur neue
 * Migrationen). Zugriffe laufen über eine Verbindung und sind synchronisiert, weil
 * Fortschrittsmeldungen auch aus Arbeits-Threads kommen.
 *
 * <p>Quellen: sqlite-jdbc https://github.com/xerial/sqlite-jdbc (Konfiguration über
 * {@link SQLiteConfig}, Fremdschlüssel müssen je Verbindung eingeschaltet werden:
 * https://www.sqlite.org/foreignkeys.html#fk_enable); Flyway Java-API
 * https://documentation.red-gate.com/flyway/reference/usage/api-java.
 */
public final class Database implements AutoCloseable {

    /** Standardort relativ zum Arbeitsverzeichnis. */
    public static final Path DEFAULT_FILE = Path.of("daten", "acf.db");
    static final String MIGRATIONS = "classpath:db/migration";

    private static final Logger LOG = LoggerFactory.getLogger(Database.class);

    /** Liest eine Zeile des Ergebnisses. */
    @FunctionalInterface
    interface Row<T> {
        T map(ResultSet rs) throws SQLException;
    }

    private final Path file;
    private final Connection connection;

    private Database(Path file, Connection connection) {
        this.file = file;
        this.connection = connection;
    }

    /** Öffnet (oder erzeugt) die Datenbankdatei und bringt das Schema auf den neuesten Stand. */
    public static Database open(Path file) {
        return open(file, MIGRATIONS);
    }

    /** Wie {@link #open(Path)}, mit frei wählbaren Migrationsorten (Tests). */
    static Database open(Path file, String... locations) {
        Path absolute = file.toAbsolutePath().normalize();
        try {
            if (absolute.getParent() != null) {
                Files.createDirectories(absolute.getParent());
            }
        } catch (IOException e) {
            throw new PersistenceException("Ordner für die Datenbank kann nicht angelegt werden: "
                    + absolute.getParent(), e);
        }
        SQLiteConfig config = new SQLiteConfig();
        config.enforceForeignKeys(true);
        config.setBusyTimeout(10_000);
        SQLiteDataSource dataSource = new SQLiteDataSource(config);
        dataSource.setUrl("jdbc:sqlite:" + absolute);
        try {
            MigrateResult result = Flyway.configure()
                    .dataSource(dataSource)
                    .locations(locations)
                    .load()
                    .migrate();
            if (result.migrationsExecuted > 0) {
                LOG.info("Datenbank {}: {} Migration(en) ausgeführt, Schema-Version {}", absolute,
                        result.migrationsExecuted, result.targetSchemaVersion);
            }
        } catch (FlywayException e) {
            throw new PersistenceException("Die Datenbank " + absolute + " konnte nicht eingerichtet werden: "
                    + e.getMessage(), e);
        }
        try {
            return new Database(absolute, dataSource.getConnection());
        } catch (SQLException e) {
            throw new PersistenceException("Die Datenbank " + absolute + " kann nicht geöffnet werden: "
                    + e.getMessage(), e);
        }
    }

    public Path file() {
        return file;
    }

    /** Aktuelle Schema-Version laut Flyway (z. B. "1"). */
    public String schemaVersion() {
        return queryOne("SELECT version FROM flyway_schema_history WHERE success = 1 AND version IS NOT NULL "
                + "ORDER BY installed_rank DESC LIMIT 1", rs -> rs.getString(1)).orElse("");
    }

    // ------------------------------------------------------------------ JDBC-Hilfen

    synchronized long insert(String sql, Object... params) {
        try (PreparedStatement statement = prepare(sql, params)) {
            statement.executeUpdate();
            try (Statement last = connection.createStatement();
                 ResultSet rs = last.executeQuery("SELECT last_insert_rowid()")) {
                rs.next();
                return rs.getLong(1);
            }
        } catch (SQLException e) {
            throw failure(sql, e);
        }
    }

    synchronized int update(String sql, Object... params) {
        try (PreparedStatement statement = prepare(sql, params)) {
            return statement.executeUpdate();
        } catch (SQLException e) {
            throw failure(sql, e);
        }
    }

    synchronized <T> List<T> query(String sql, Row<T> row, Object... params) {
        try (PreparedStatement statement = prepare(sql, params); ResultSet rs = statement.executeQuery()) {
            List<T> result = new ArrayList<>();
            while (rs.next()) {
                result.add(row.map(rs));
            }
            return result;
        } catch (SQLException e) {
            throw failure(sql, e);
        }
    }

    synchronized <T> Optional<T> queryOne(String sql, Row<T> row, Object... params) {
        List<T> result = query(sql, row, params);
        return result.isEmpty() ? Optional.empty() : Optional.of(result.get(0));
    }

    /** Führt {@code work} als eine Transaktion aus: alles oder nichts. */
    synchronized <T> T transaction(Supplier<T> work) {
        try {
            connection.setAutoCommit(false);
            try {
                T result = work.get();
                connection.commit();
                return result;
            } catch (RuntimeException e) {
                connection.rollback();
                throw e;
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new PersistenceException("Datenbank-Transaktion fehlgeschlagen: " + e.getMessage(), e);
        }
    }

    private PreparedStatement prepare(String sql, Object... params) throws SQLException {
        PreparedStatement statement = connection.prepareStatement(sql);
        for (int i = 0; i < params.length; i++) {
            Object value = params[i];
            int index = i + 1;
            if (value == null) {
                statement.setNull(index, Types.NULL);
            } else if (value instanceof Instant instant) {
                statement.setString(index, instant.toString());
            } else if (value instanceof Boolean flag) {
                statement.setInt(index, flag ? 1 : 0);
            } else if (value instanceof Path path) {
                statement.setString(index, path.toString());
            } else if (value instanceof Enum<?>) {
                throw new IllegalArgumentException("Aufzählungen bitte als Datenbankwert übergeben: " + value);
            } else {
                statement.setObject(index, value);
            }
        }
        return statement;
    }

    private PersistenceException failure(String sql, SQLException e) {
        LOG.error("SQL-Fehler bei '{}'", sql.length() > 80 ? sql.substring(0, 80) + "…" : sql, e);
        return new PersistenceException("Datenbankfehler: " + e.getMessage(), e);
    }

    // ------------------------------------------------------------------ Lesen von Spalten

    static Long longOrNull(ResultSet rs, String column) throws SQLException {
        Object value = rs.getObject(column);
        return value == null ? null : ((Number) value).longValue();
    }

    static Integer intOrNull(ResultSet rs, String column) throws SQLException {
        Object value = rs.getObject(column);
        return value == null ? null : ((Number) value).intValue();
    }

    static Double doubleOrNull(ResultSet rs, String column) throws SQLException {
        Object value = rs.getObject(column);
        return value == null ? null : ((Number) value).doubleValue();
    }

    static Instant instantOrNull(ResultSet rs, String column) throws SQLException {
        String value = rs.getString(column);
        return value == null ? null : Instant.parse(value);
    }

    static Path pathOrNull(ResultSet rs, String column) throws SQLException {
        String value = rs.getString(column);
        return value == null ? null : Path.of(value);
    }

    @Override
    public synchronized void close() {
        try {
            connection.close();
        } catch (SQLException e) {
            LOG.warn("Datenbank konnte nicht sauber geschlossen werden: {}", e.getMessage());
        }
    }
}
