package de.acf.cli;

import de.acf.ai.key.ApiKeyStore;
import de.acf.ai.key.ApiKeys;

import java.io.BufferedReader;
import java.io.Console;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * Was alle Befehle von außen brauchen: Konsole, Schlüsselablage, Umgebungsvariablen und
 * Eingabe. In Tests werden Ablage, Umgebung und Eingabe ersetzt.
 */
record CliContext(PrintStream console, ApiKeyStore keyStore, Map<String, String> environment, Input input) {

    /** Liest Eingaben des Nutzers. */
    interface Input {

        /** Verdeckte Eingabe ohne Anzeige; {@code null}, wenn keine Konsole vorhanden ist. */
        char[] readHidden(String prompt);

        /** Eine Zeile aus der Standardeingabe; {@code null} am Ende der Eingabe. */
        String readLine();

        /** {@code true}, wenn eine interaktive Konsole vorhanden ist (verdeckte Eingabe möglich). */
        boolean interactive();
    }

    ApiKeys apiKeys() {
        return new ApiKeys(keyStore, environment);
    }

    /** Eingabe über {@link System#console()} bzw. die Standardeingabe. */
    static Input systemInput() {
        return new Input() {
            private BufferedReader stdin;

            @Override
            public char[] readHidden(String prompt) {
                Console console = System.console();
                return console == null ? null : console.readPassword("%s", prompt);
            }

            @Override
            public String readLine() {
                Console console = System.console();
                if (console != null) {
                    return console.readLine();
                }
                try {
                    if (stdin == null) {
                        stdin = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
                    }
                    return stdin.readLine();
                } catch (IOException e) {
                    return null;
                }
            }

            @Override
            public boolean interactive() {
                return System.console() != null;
            }
        };
    }
}
