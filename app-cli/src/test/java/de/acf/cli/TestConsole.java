package de.acf.cli;

import de.acf.ai.key.ApiKeyStore;
import picocli.CommandLine;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** Kommandozeile mit Testablage, Testumgebung und vorgegebenen Eingaben. */
final class TestConsole {

    /** Schlüsselablage im Speicher. */
    static final class MemoryStore implements ApiKeyStore {
        final Map<String, String> values = new HashMap<>();
        boolean available = true;

        @Override
        public String description() {
            return "Testablage";
        }

        @Override
        public boolean isAvailable() {
            return available;
        }

        @Override
        public String unavailableReason() {
            return "Testablage nicht verfügbar";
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

    final ByteArrayOutputStream buffer = new ByteArrayOutputStream();
    final MemoryStore store = new MemoryStore();
    final Map<String, String> environment = new HashMap<>();
    final Deque<String> lines = new ArrayDeque<>();
    final Deque<String> hidden = new ArrayDeque<>();
    boolean interactive = true;
    /** Jeder Test bekommt eine eigene, leere Verlaufsdatenbank. */
    final Path database;

    TestConsole() {
        try {
            database = Files.createTempDirectory("acf-test-db").resolve("acf.db");
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
        environment.put(DatabaseOptions.ENV, database.toString());
    }

    int run(String... args) {
        PrintStream console = new PrintStream(buffer, true, StandardCharsets.UTF_8);
        CliContext.Input input = new CliContext.Input() {
            @Override
            public char[] readHidden(String prompt) {
                console.print(prompt);
                String value = hidden.pollFirst();
                return value == null ? null : value.toCharArray();
            }

            @Override
            public String readLine() {
                return lines.pollFirst();
            }

            @Override
            public boolean interactive() {
                return interactive;
            }
        };
        CommandLine commandLine = Main.commandLine(new CliContext(console, store, Map.copyOf(environment), input));
        return commandLine.execute(args);
    }

    String output() {
        return buffer.toString(StandardCharsets.UTF_8);
    }

    static Path repoRoot() {
        Path root = Path.of("").toAbsolutePath();
        while (!Files.exists(root.resolve("samples/story-zukunft.json"))) {
            root = root.getParent();
        }
        return root;
    }
}
