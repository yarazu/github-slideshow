package de.acf.ai.key;

import com.github.javakeyring.BackendNotSupportedException;
import com.github.javakeyring.Keyring;
import com.github.javakeyring.KeyringStorageType;
import com.github.javakeyring.PasswordAccessException;

import java.util.Locale;
import java.util.Optional;

/**
 * Schlüsselablage in der Windows-Anmeldeinformationsverwaltung (Credential Manager).
 *
 * <p>Bibliothek: java-keyring 1.0.4 (https://github.com/javakeyring/java-keyring, BSD-3-Clause).
 * Sie ruft über JNA die Win32-Funktionen {@code CredWriteA}/{@code CredReadA}/{@code CredDeleteA}
 * (Typ {@code CRED_TYPE_GENERIC}, {@code CRED_PERSIST_LOCAL_MACHINE}) auf – Doku:
 * https://learn.microsoft.com/windows/win32/api/wincred/nf-wincred-credwritea.
 * Der Eintrag erscheint unter „Windows-Anmeldeinformationen → Generische Anmeldeinformationen“
 * mit dem Namen {@code <Dienst>\<Konto>} ({@value #SERVICE}\anthropic).
 *
 * <p><b>Unter Windows ungetestet</b> (Entwicklung in einer Linux-Umgebung).
 */
public final class WindowsCredentialStore implements ApiKeyStore {

    /** Dienstname des Eintrags; das Konto ist der Anbieter (z. B. "anthropic"). */
    public static final String SERVICE = "AI Content Factory Pro";

    private final String osName;

    public WindowsCredentialStore() {
        this(System.getProperty("os.name", ""));
    }

    WindowsCredentialStore(String osName) {
        this.osName = osName;
    }

    @Override
    public String description() {
        return "Windows-Anmeldeinformationsverwaltung (Eintrag \"" + SERVICE + "\")";
    }

    @Override
    public boolean isAvailable() {
        return osName.toLowerCase(Locale.ROOT).startsWith("windows");
    }

    @Override
    public String unavailableReason() {
        return "Die sichere Schlüsselablage nutzt die Windows-Anmeldeinformationsverwaltung und ist auf diesem "
                + "System (" + osName + ") nicht verfügbar.";
    }

    @Override
    public Optional<String> read(String provider) {
        if (!isAvailable()) {
            return Optional.empty();
        }
        Keyring keyring = open();
        try {
            String value = keyring.getPassword(SERVICE, provider);
            return value == null || value.isBlank() ? Optional.empty() : Optional.of(value);
        } catch (PasswordAccessException e) {
            // java-keyring meldet einen fehlenden Eintrag ebenfalls als PasswordAccessException.
            return Optional.empty();
        } catch (KeyStoreException e) {
            throw e;
        } catch (Exception e) {
            throw new KeyStoreException("Schlüssel konnte nicht gelesen werden: " + e.getMessage(), e);
        } finally {
            close(keyring);
        }
    }

    @Override
    public void save(String provider, String key) {
        requireAvailable();
        Keyring keyring = open();
        try {
            keyring.setPassword(SERVICE, provider, key);
        } catch (KeyStoreException e) {
            throw e;
        } catch (Exception e) {
            throw new KeyStoreException("Schlüssel konnte nicht gespeichert werden: " + e.getMessage(), e);
        } finally {
            close(keyring);
        }
    }

    @Override
    public boolean delete(String provider) {
        requireAvailable();
        if (read(provider).isEmpty()) {
            return false;
        }
        Keyring keyring = open();
        try {
            keyring.deletePassword(SERVICE, provider);
            return true;
        } catch (KeyStoreException e) {
            throw e;
        } catch (Exception e) {
            throw new KeyStoreException("Schlüssel konnte nicht gelöscht werden: " + e.getMessage(), e);
        } finally {
            close(keyring);
        }
    }

    private void requireAvailable() {
        if (!isAvailable()) {
            throw new KeyStoreException(unavailableReason());
        }
    }

    private static void close(Keyring keyring) {
        try {
            keyring.close();
        } catch (Exception e) {
            // Schließen ist für den Credential Manager ohne Wirkung; Fehler hier sind unkritisch.
        }
    }

    private static Keyring open() {
        try {
            return Keyring.create(KeyringStorageType.WINDOWS_CREDENTIAL_STORE);
        } catch (BackendNotSupportedException e) {
            throw new KeyStoreException("Windows-Anmeldeinformationsverwaltung nicht erreichbar: " + e.getMessage(), e);
        }
    }
}
