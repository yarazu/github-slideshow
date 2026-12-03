package de.acf.persistence;

import java.time.Instant;
import java.util.List;

/** Aufrufe von KI-Anbietern mit Verbrauch und Kosten. Inhalte (Prompts, Antworten) werden nie gespeichert. */
public final class ApiCallRepository {

    /**
     * Ein Aufruf.
     *
     * @param purpose    Zweck, z. B. "Story-Entwurf"
     * @param characters abgerechnete Zeichen (Anbieter, die nach Zeichen abrechnen), sonst {@code null}
     * @param cost       Kosten in {@code currency}; {@code null}, wenn kein Preis bekannt ist
     */
    public record ApiCall(Long runId, String provider, String model, String purpose, long inputTokens,
                          long outputTokens, long cacheWriteTokens, long cacheReadTokens, Long characters,
                          double seconds, Double cost, String currency) {
    }

    public record ApiCallRecord(long id, Instant createdAt, ApiCall call) {
    }

    private final Database db;

    public ApiCallRepository(Database db) {
        this.db = db;
    }

    public long save(ApiCall call, Instant now) {
        return db.insert("""
                        INSERT INTO api_calls (run_id, provider, model, purpose, input_tokens, output_tokens,
                                               cache_write_tokens, cache_read_tokens, characters, seconds, cost,
                                               currency, created_at)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""",
                call.runId(), call.provider(), call.model(), call.purpose(), call.inputTokens(), call.outputTokens(),
                call.cacheWriteTokens(), call.cacheReadTokens(), call.characters(), call.seconds(), call.cost(),
                call.currency(), now);
    }

    public List<ApiCallRecord> forRun(long runId) {
        return db.query("SELECT * FROM api_calls WHERE run_id = ? ORDER BY id", rs -> new ApiCallRecord(
                rs.getLong("id"), Database.instantOrNull(rs, "created_at"), new ApiCall(
                Database.longOrNull(rs, "run_id"), rs.getString("provider"), rs.getString("model"),
                rs.getString("purpose"), rs.getLong("input_tokens"), rs.getLong("output_tokens"),
                rs.getLong("cache_write_tokens"), rs.getLong("cache_read_tokens"),
                Database.longOrNull(rs, "characters"), rs.getDouble("seconds"), Database.doubleOrNull(rs, "cost"),
                rs.getString("currency"))), runId);
    }
}
