package de.acf.persistence;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.List;

/** Kennzahlen für das Dashboard, direkt aus der Datenbank gezählt. */
public final class StatsRepository {

    /**
     * Kosten in einer Währung.
     *
     * @param cost Summe der bekannten Kosten
     */
    public record CostSum(String currency, double cost) {
    }

    /**
     * Kennzahlen.
     *
     * @param videosTotal         gespeicherte Videos (ohne gelöschte)
     * @param videosToday         davon heute erzeugt (lokale Zeitzone)
     * @param videosThisWeek      davon seit Montag dieser Woche
     * @param runsSucceeded       Läufe „erfolgreich“
     * @param runsQaFailed        Läufe mit Video, aber fehlgeschlagener QA-Prüfung
     * @param runsFailed          Läufe „fehlgeschlagen“
     * @param runsCancelled       Läufe „abgebrochen“
     * @param runsOpen            Läufe ohne Abschluss („läuft“ – in einer anderen App oder unterbrochen)
     * @param apiCalls            gespeicherte KI-Aufrufe
     * @param inputTokens         Summe Eingabe-Tokens (inkl. Cache)
     * @param outputTokens        Summe Ausgabe-Tokens
     * @param costs               Summe der Kosten je Währung
     * @param callsWithoutPrice   Aufrufe, für die kein Preis bekannt war (nicht in den Kosten enthalten)
     */
    public record Stats(int videosTotal, int videosToday, int videosThisWeek, int runsSucceeded, int runsQaFailed,
                        int runsFailed, int runsCancelled, int runsOpen, int apiCalls, long inputTokens,
                        long outputTokens, List<CostSum> costs, int callsWithoutPrice) {

        public int runsTotal() {
            return runsSucceeded + runsQaFailed + runsFailed + runsCancelled + runsOpen;
        }
    }

    private final Database db;

    public StatsRepository(Database db) {
        this.db = db;
    }

    /**
     * @param now  aktueller Zeitpunkt
     * @param zone Zeitzone für „heute“ und „diese Woche“ (Woche beginnt am Montag)
     */
    public Stats stats(Instant now, ZoneId zone) {
        LocalDate today = LocalDate.ofInstant(now, zone);
        Instant startOfDay = today.atStartOfDay(zone).toInstant();
        Instant startOfWeek = today.with(TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))
                .atStartOfDay(zone).toInstant();

        int[] videos = db.queryOne("""
                        SELECT COUNT(*),
                               COALESCE(SUM(julianday(created_at) >= julianday(?)), 0),
                               COALESCE(SUM(julianday(created_at) >= julianday(?)), 0)
                        FROM videos""",
                rs -> new int[]{rs.getInt(1), rs.getInt(2), rs.getInt(3)}, startOfDay, startOfWeek).orElseThrow();
        int[] runs = db.queryOne("""
                        SELECT COALESCE(SUM(status = 'erfolgreich'), 0), COALESCE(SUM(status = 'qa_fehlgeschlagen'), 0),
                               COALESCE(SUM(status = 'fehlgeschlagen'), 0), COALESCE(SUM(status = 'abgebrochen'), 0),
                               COALESCE(SUM(status = 'laeuft'), 0)
                        FROM workflow_runs""",
                rs -> new int[]{rs.getInt(1), rs.getInt(2), rs.getInt(3), rs.getInt(4), rs.getInt(5)}).orElseThrow();
        long[] calls = db.queryOne("""
                        SELECT COUNT(*), COALESCE(SUM(input_tokens + cache_write_tokens + cache_read_tokens), 0),
                               COALESCE(SUM(output_tokens), 0), COALESCE(SUM(cost IS NULL), 0)
                        FROM api_calls""",
                rs -> new long[]{rs.getLong(1), rs.getLong(2), rs.getLong(3), rs.getLong(4)}).orElseThrow();
        List<CostSum> costs = db.query("""
                        SELECT currency, SUM(cost) FROM api_calls WHERE cost IS NOT NULL
                        GROUP BY currency ORDER BY currency""",
                rs -> new CostSum(rs.getString(1), rs.getDouble(2)));
        return new Stats(videos[0], videos[1], videos[2], runs[0], runs[1], runs[2], runs[3], runs[4],
                (int) calls[0], calls[1], calls[2], costs, (int) calls[3]);
    }
}
