package de.acf.ai.cost;

import de.acf.ai.TextResponse;
import de.acf.ai.TokenUsage;
import de.acf.core.json.JsonFormatException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

class PriceTableTest {

    private static Path shippedTable() {
        Path root = Path.of("").toAbsolutePath();
        while (!Files.exists(root.resolve("config/preise.json"))) {
            root = root.getParent();
        }
        return root.resolve("config/preise.json");
    }

    @Test
    void shippedTableIsValidAndNamesItsSource() {
        PriceTable table = PriceTable.read(shippedTable());
        assertThat(table.currency()).isEqualTo("USD");
        assertThat(table.source()).startsWith("https://platform.claude.com/docs/");
        assertThat(table.retrieved()).isNotBlank();
        assertThat(table.price("anthropic", "claude-opus-5-5")).isPresent();
    }

    @Test
    void costIsComputedFromAllTokenKinds(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("preise.json");
        Files.writeString(file, """
                {"currency":"USD","source":"https://example.invalid/preise","retrieved":"2026-12-03",
                 "providers":{"anthropic":{"m":{"inputPerMTok":4,"outputPerMTok":20,
                   "cacheWritePerMTok":5,"cacheReadPerMTok":0.2}}}}""");
        PriceTable table = PriceTable.read(file);
        TokenUsage usage = new TokenUsage("anthropic", "m", 1_000_000, 500_000, 200_000, 1_000_000);
        assertThat(table.cost(usage)).get().satisfies(c -> assertThat(c).isCloseTo(4 + 10 + 1 + 0.2, within(1e-9)));
        assertThat(table.cost(new TokenUsage("anthropic", "unbekannt", 1, 1, 0, 0))).isEmpty();

        CostLedger ledger = new CostLedger(table);
        ledger.record("Entwurf", new TextResponse("x", usage, 12.5));
        ledger.record("Fremd", new TextResponse("x", new TokenUsage("anthropic", "unbekannt", 10, 10, 0, 0), 1));
        assertThat(ledger.totalCost()).isCloseTo(15.2, within(1e-9));
        assertThat(ledger.hasUnpricedEntries()).isTrue();
        assertThat(ledger.toText()).contains("Entwurf", "15.2000 USD", "Preis unbekannt", "example.invalid");
        Path json = dir.resolve("kosten.json");
        ledger.writeJson(json);
        assertThat(Files.readString(json)).contains("\"totalCost\"", "\"purpose\" : \"Entwurf\"")
                .doesNotContain("\"text\"");
    }

    @Test
    void incompleteTableIsRejectedWithClearMessage(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("preise.json");
        Files.writeString(file, """
                {"currency":"USD","retrieved":"2026-12-03",
                 "providers":{"anthropic":{"m":{"inputPerMTok":4}}}}""");
        assertThatThrownBy(() -> PriceTable.read(file)).isInstanceOf(JsonFormatException.class)
                .hasMessageContaining("source").hasMessageContaining("outputPerMTok");
        assertThatThrownBy(() -> PriceTable.read(dir.resolve("fehlt.json"))).hasMessageContaining("nicht gefunden");
    }
}
