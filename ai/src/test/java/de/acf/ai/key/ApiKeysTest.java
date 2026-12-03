package de.acf.ai.key;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ApiKeysTest {

    /** Ablage im Speicher (nur für Tests). */
    static final class MemoryStore implements ApiKeyStore {
        final Map<String, String> values = new HashMap<>();

        @Override
        public String description() {
            return "Testablage";
        }

        @Override
        public boolean isAvailable() {
            return true;
        }

        @Override
        public String unavailableReason() {
            return "";
        }

        @Override
        public Optional<String> read(String provider) {
            return Optional.ofNullable(values.get(provider));
        }

        @Override
        public void save(String provider, String key) {
            values.put(provider, key);
        }

        @Override
        public boolean delete(String provider) {
            return values.remove(provider) != null;
        }
    }

    @Test
    void maskShowsOnlyPrefixAndLastFourCharacters() {
        assertThat(ApiKeys.mask("sk-ant-api03-abcdefghijklmnopqrstuvwxyz-WXYZ")).isEqualTo("sk-ant-…WXYZ");
        assertThat(ApiKeys.mask("kurz")).isEqualTo("****");
        assertThat(ApiKeys.mask(null)).isEqualTo("(leer)");
    }

    @Test
    void storeWinsOverEnvironmentAndFoundNeverPrintsTheKey() {
        MemoryStore store = new MemoryStore();
        store.save(ApiKeys.ANTHROPIC, "sk-ant-aus-der-ablage-1111");
        ApiKeys keys = new ApiKeys(store, Map.of(ApiKeys.ANTHROPIC_ENV, "sk-ant-aus-der-umgebung-2222"));
        ApiKeys.Found found = keys.anthropic().orElseThrow();
        assertThat(found.source()).isEqualTo(ApiKeys.Source.STORE);
        assertThat(found.toString()).doesNotContain("aus-der-ablage");

        store.delete(ApiKeys.ANTHROPIC);
        assertThat(keys.anthropic()).get().extracting(ApiKeys.Found::source).isEqualTo(ApiKeys.Source.ENVIRONMENT);
        assertThat(new ApiKeys(store, Map.of()).anthropic()).isEmpty();
    }

    @Test
    void formatWarnings() {
        assertThat(ApiKeys.formatWarning("sk-ant-abc")).isNull();
        assertThat(ApiKeys.formatWarning("abc def")).contains("Leerzeichen");
        assertThat(ApiKeys.formatWarning("abc")).contains("sk-ant-");
    }

    @Test
    void windowsStoreIsUnavailableElsewhereWithClearMessage() {
        WindowsCredentialStore linux = new WindowsCredentialStore("Linux");
        assertThat(linux.isAvailable()).isFalse();
        assertThat(linux.read(ApiKeys.ANTHROPIC)).isEmpty();
        assertThat(linux.unavailableReason()).contains("Windows-Anmeldeinformationsverwaltung", "Linux");
        assertThatThrownBy(() -> linux.save(ApiKeys.ANTHROPIC, "x")).isInstanceOf(KeyStoreException.class);
        assertThat(new WindowsCredentialStore("Windows 11").isAvailable()).isTrue();
    }
}
