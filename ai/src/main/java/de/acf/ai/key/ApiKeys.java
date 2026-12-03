package de.acf.ai.key;

import java.util.Map;
import java.util.Optional;

/**
 * Findet den API-Schlüssel eines Anbieters: zuerst in der sicheren Ablage, sonst in der
 * Umgebungsvariable (für Linux/CI, wo es keinen Credential Manager gibt). Schlüssel werden
 * nur maskiert angezeigt und nie geloggt.
 */
public final class ApiKeys {

    public static final String ANTHROPIC = "anthropic";
    /** Umgebungsvariable, die auch das offizielle SDK verwendet. */
    public static final String ANTHROPIC_ENV = "ANTHROPIC_API_KEY";
    /** Offizielle Seite zum Erstellen eines Schlüssels. */
    public static final String ANTHROPIC_KEY_PAGE = "https://platform.claude.com/settings/keys";

    /** Woher ein Schlüssel stammt. */
    public enum Source {
        STORE,
        ENVIRONMENT
    }

    /** Ein gefundener Schlüssel; {@link #toString()} zeigt ihn nur maskiert. */
    public record Found(String key, Source source, String location) {

        @Override
        public String toString() {
            return "Found[key=" + mask(key) + ", source=" + source + ", location=" + location + "]";
        }
    }

    private final ApiKeyStore store;
    private final Map<String, String> environment;

    public ApiKeys(ApiKeyStore store, Map<String, String> environment) {
        this.store = store;
        this.environment = Map.copyOf(environment);
    }

    public ApiKeyStore store() {
        return store;
    }

    public Optional<Found> anthropic() {
        if (store.isAvailable()) {
            Optional<String> stored = store.read(ANTHROPIC);
            if (stored.isPresent()) {
                return Optional.of(new Found(stored.get().strip(), Source.STORE, store.description()));
            }
        }
        String env = environment.get(ANTHROPIC_ENV);
        if (env != null && !env.isBlank()) {
            return Optional.of(new Found(env.strip(), Source.ENVIRONMENT, "Umgebungsvariable " + ANTHROPIC_ENV));
        }
        return Optional.empty();
    }

    /**
     * Maskiert einen Schlüssel für die Anzeige: Präfix bis zum zweiten Bindestrich und die
     * letzten 4 Zeichen, z. B. {@code sk-ant-…abcd}. Kurze Werte werden vollständig verdeckt.
     */
    public static String mask(String key) {
        if (key == null || key.isEmpty()) {
            return "(leer)";
        }
        if (key.length() < 16) {
            return "****";
        }
        int prefixEnd = key.startsWith("sk-ant-") ? "sk-ant-".length() : 3;
        return key.substring(0, prefixEnd) + "…" + key.substring(key.length() - 4);
    }

    /** Grobe Formatprüfung; liefert einen Hinweis oder {@code null}. Der echte Test ist der Verbindungstest. */
    public static String formatWarning(String key) {
        if (key.chars().anyMatch(Character::isWhitespace)) {
            return "Der Schlüssel enthält Leerzeichen oder Zeilenumbrüche.";
        }
        if (!key.startsWith("sk-ant-")) {
            return "Anthropic-Schlüssel beginnen üblicherweise mit \"sk-ant-\".";
        }
        return null;
    }
}
