package de.acf.ai.key;

import java.util.Optional;

/** Sichere Ablage für API-Schlüssel (Windows: Credential Manager). */
public interface ApiKeyStore {

    /** Beschreibung für Anzeigen, z. B. "Windows-Anmeldeinformationsverwaltung". */
    String description();

    /** {@code true}, wenn die Ablage auf diesem System nutzbar ist. */
    boolean isAvailable();

    /** Grund, warum die Ablage nicht nutzbar ist (nur sinnvoll, wenn {@link #isAvailable()} falsch ist). */
    String unavailableReason();

    Optional<String> read(String provider);

    void save(String provider, String key);

    /** @return {@code true}, wenn ein Eintrag gelöscht wurde */
    boolean delete(String provider);
}
