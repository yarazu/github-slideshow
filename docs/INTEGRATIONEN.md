# Integrationen und Quellen

Für jede externe Integration: verwendete Schnittstelle, offizielle Dokumentation und Teststand.
Meilenstein 1: nur lokale Programme. Meilenstein 2: Anthropic Claude (Skripterzeugung) und die
Windows-Anmeldeinformationsverwaltung (Schlüsselablage).

## FFmpeg / FFprobe (lokale Programme)

Aufruf als externer Prozess (`audio/.../ExternalProcess.java`), Pfad konfigurierbar
(`--ffmpeg`, `--ffprobe`, `ACF_FFMPEG`, `ACF_FFPROBE`, `tools/`, `PATH`).

| Verwendung | Code | Dokumentation |
|---|---|---|
| Rohbilder per Pipe (`-f rawvideo -pix_fmt bgr0 -s WxH -framerate 30 -i pipe:0`) | `render/.../encode/FfmpegVideoEncoder.java` | <https://ffmpeg.org/ffmpeg-formats.html#rawvideo>, <https://ffmpeg.org/ffmpeg.html> |
| H.264 mit libx264 (`-preset`, `-tune animation`, `-crf`, `-pix_fmt yuv420p`, `-g`) | `FfmpegVideoEncoder.java` | <https://trac.ffmpeg.org/wiki/Encode/H.264>, <https://ffmpeg.org/ffmpeg-codecs.html#libx264_002c-libx264rgb> |
| AAC-Ton (`-c:a aac -b:a 160k -ar 48000 -ac 2`) | `FfmpegVideoEncoder.java` | <https://trac.ffmpeg.org/wiki/Encode/AAC>, <https://ffmpeg.org/ffmpeg-codecs.html#aac> |
| MP4 mit `-movflags +faststart`, Metadaten `title`/`comment` | `FfmpegVideoEncoder.java` | <https://ffmpeg.org/ffmpeg-formats.html#mov_002c-mp4_002c-ismv> |
| Umwandlung der Sprachaufnahmen in WAV mono 48 kHz (`-ac 1 -ar 48000 -c:a pcm_s16le`) | `audio/.../ffmpeg/Ffmpeg.java` | <https://ffmpeg.org/ffmpeg.html#Audio-Options> |
| Schwarzbild-Prüfung (`blackdetect=d=0.1:pix_th=0.10`) | `render/.../qa/QaCheck.java` | <https://ffmpeg.org/ffmpeg-filters.html#blackdetect> |
| Lautstärke-Prüfung (`volumedetect`) | `QaCheck.java` | <https://ffmpeg.org/ffmpeg-filters.html#volumedetect> |
| Einzelbild-Export (`-ss T -i video -frames:v 1 bild.png`) | `QaCheck.java` | <https://ffmpeg.org/ffmpeg.html#Main-options> |
| Medien-Infos als JSON (`-v error -print_format json -show_format -show_streams`) | `audio/.../ffmpeg/Ffprobe.java` | <https://ffmpeg.org/ffprobe.html> |

Teststand: lokal getestet mit FFmpeg 6.1.1 (Ubuntu-Paket) in der Linux-Cloud-Umgebung –
Unit-Tests mit echter Kodierung (`EncodeAndQaIntegrationTest`) und vollständiger Videolauf.
Unter Windows ungetestet.

## Piper (lokale Offline-Sprachausgabe)

| Punkt | Wert |
|---|---|
| Programm | Piper 2023.11.14-2, <https://github.com/rhasspy/piper/releases/tag/2023.11.14-2> |
| Aufruf | `piper --model M.onnx --config M.onnx.json --output_file A.wav [--espeak_data DIR]`, Text über die Standardeingabe (UTF-8) – siehe <https://github.com/rhasspy/piper#usage> und `piper --help` |
| Code | `audio/.../piper/PiperTts.java`, Stimmensuche `PiperVoiceCatalog.java` |
| Stimmen | aktuell: <https://huggingface.co/rhasspy/piper-voices> (Dateien `de_DE-<name>-<qualität>.onnx` + `.onnx.json`); in der Cloud verwendet: Release v0.0.2, <https://github.com/rhasspy/piper/releases/tag/v0.0.2> |
| Besonderheit | Stimmen aus v0.0.2 enthalten in `phoneme_id_map` nur „ç“; das aktuelle Piper zerlegt es in „c“ + U+0327. `PiperVoiceCatalog` schreibt dann eine korrigierte Kopie der Konfiguration (Original bleibt unverändert). |

Teststand: lokal getestet (Linux, Stimmen thorsten-low und kerstin-low) – `PiperIntegrationTest`
und vollständiger Videolauf. Windows-Version von Piper und Stimmen von Hugging Face: ungetestet.

## Anthropic Claude (Skripterzeugung, Meilenstein 2)

**Teststand: ungetestet gegen die echte API.** In der Entwicklungsumgebung war kein Schlüssel
hinterlegt; alle Tests laufen gegen einen lokalen Mock-Server (`ai/src/testFixtures/.../MockAnthropicServer.java`),
der die dokumentierten Antwortformate nachbildet. Geprüft am 2026-12-03.

| Punkt | Wert | Quelle |
|---|---|---|
| SDK | offizielles Java-SDK `com.anthropic:anthropic-java` **3.16.0** (Maven Central), Client `AnthropicOkHttpClient` | <https://platform.claude.com/docs/en/api/sdks/java>, <https://github.com/anthropics/anthropic-sdk-java> |
| Client-Konfiguration | ausdrücklich `apiKey`, `baseUrl` (`https://api.anthropic.com`), `timeout` (Standard 600 s), `maxRetries` (Standard 2) – **kein** `fromEnv()`, damit fremde Umgebungsvariablen wie `ANTHROPIC_BASE_URL` nicht greifen | Java-SDK-Doku, Abschnitte „Configuration options“, „Retries“, „Timeouts“ |
| Story-Erzeugung | Messages API `POST /v1/messages` (über `client.async().messages().create(...)`, damit Strg+C die Anfrage abbricht) | <https://platform.claude.com/docs/en/api/messages> |
| Modell | Standard `claude-opus-5-5`, wählbar mit `--modell` | <https://platform.claude.com/docs/en/about-claude/models/overview> |
| Denken/Aufwand | Claude Opus 5.5 denkt immer adaptiv; `thinking` wird nicht gesendet (explizit „disabled“ wäre ein Fehler 400). Gesteuert über `output_config.effort` (Standard `medium`, wählbar mit `--aufwand`) | Modellübersicht / Migrationshinweise der Doku |
| Strukturierte Ausgabe | `output_config.format` = `{type: "json_schema", schema: …}`; Schema aus `ai/.../story/StorySchema.java`, nur unterstützte Schlüsselwörter (`type`, `properties`, `required`, `enum`, `items`, `additionalProperties: false`, `description`); Zahlenbereiche stehen nur in der Beschreibung und werden lokal geprüft | <https://platform.claude.com/docs/en/build-with-claude/structured-outputs> („JSON schema limitations“) |
| Prüfung der Antwort | lokal: JSON-Format (`StoryJson`), Story-Regeln (`StoryValidator`), 8-teilige Struktur, Darstellbarkeit (`VideoPipeline.renderErrors`); bei Fehlern genau eine erneute Anfrage mit Fehlerliste | – |
| `stop_reason` | `refusal` → verständliche Meldung; `max_tokens` → als ungültige Antwort behandelt (einmal neu anfragen); Tokens werden in beiden Fällen verbucht | <https://platform.claude.com/docs/en/api/messages> |
| Verbindungstest | `GET /v1/models/{modell}` (`client.models().retrieve(...)`), verbraucht keine Tokens | <https://platform.claude.com/docs/en/api/models> |
| Fehler | Zuordnung nach HTTP-Status: 401 Schlüssel, 402 Abrechnung, 403 Berechtigung, 404 Modell, 408/504 Zeitüberschreitung, 429 Rate-Limit bzw. `enforced_spend_limit_reached` (Ausgabenlimit), 529 überlastet, 5xx Serverfehler; Verbindungsfehler und Zeitüberschreitung getrennt | <https://platform.claude.com/docs/en/api/errors> |
| Token-Verbrauch | `usage.input_tokens`, `output_tokens`, `cache_creation_input_tokens`, `cache_read_input_tokens` je Aufruf | Messages-API-Doku |
| Preise | **nicht im Code**: `config/preise.json` (USD je Million Tokens, Stand 2026-12-03, z. B. Opus 5.5: 4 Eingabe / 20 Ausgabe) | <https://platform.claude.com/docs/en/about-claude/pricing> |
| Schlüssel | erstellt unter <https://platform.claude.com/settings/keys>; Guthaben unter <https://platform.claude.com/settings/billing> (keine Gratisstufe) | <https://platform.claude.com/docs/en/manage-claude/api-keys> |

Bewusst nicht umgesetzt:
- **Server-seitige Fallbacks bei Ablehnung** (`fallbacks`, Beta-Header `server-side-fallback-2026-07-01`):
  bräuchten den Beta-Endpunkt; bei Cartoon-Geschichten ist eine Ablehnung unwahrscheinlich. Eine
  Ablehnung wird stattdessen als verständlicher Fehler gemeldet. Kann bei Bedarf nachgerüstet werden.
- **Streaming**: Die Story ist kurz (Obergrenze 20.000 Ausgabe-Tokens); das Zeitlimit ist ausdrücklich
  gesetzt. Fortschritt wird pro Schritt angezeigt.
- **Prompt-Caching**: Die Anfragen sind klein und einmalig; kein spürbarer Nutzen.
- **Schlüssel mit Organisations-Geltungsbereich** brauchen den Header `anthropic-workspace-id`; nicht
  unterstützt – die API-Meldung wird angezeigt, README empfiehlt einen auf einen Arbeitsbereich beschränkten Schlüssel.

## Windows-Anmeldeinformationsverwaltung (Schlüsselablage, Meilenstein 2)

**Teststand: unter Windows ungetestet** (Entwicklung unter Linux). Unter Linux ist die Ablage
bewusst nicht verfügbar; dort wird nur die Umgebungsvariable `ANTHROPIC_API_KEY` gelesen.

| Punkt | Wert |
|---|---|
| Bibliothek | java-keyring **1.0.4** (`com.github.javakeyring:java-keyring`, BSD-3-Clause), <https://github.com/javakeyring/java-keyring> |
| Aufruf | `Keyring.create(KeyringStorageType.WINDOWS_CREDENTIAL_STORE)`, `getPassword/setPassword/deletePassword("AI Content Factory Pro", "anthropic")` – Code: `ai/.../key/WindowsCredentialStore.java` |
| Win32-Funktionen | `CredWriteA`, `CredReadA`, `CredDeleteA` (Typ `CRED_TYPE_GENERIC`, `CRED_PERSIST_LOCAL_MACHINE`, Inhalt UTF-16LE) über JNA – Doku: <https://learn.microsoft.com/windows/win32/api/wincred/nf-wincred-credwritea> |
| Sichtbar unter | Systemsteuerung → Anmeldeinformationsverwaltung → Windows-Anmeldeinformationen → Generische Anmeldeinformationen |

Begründung der Bibliothekswahl:
- **JNA allein** (`jna-platform` 5.19.1) wurde geprüft: Es enthält **keine** Bindungen für
  `CredRead/CredWrite/CredDelete` (per `javap` kontrolliert). Eigene Bindungen (Struktur `CREDENTIAL`)
  wären ungetesteter Eigenbau an einer heiklen Stelle.
- **java-keyring** bringt genau diese Bindungen fertig mit, ist seit Jahren in Gebrauch, braucht keinen
  nativen Build (nutzt JNA) und unterstützt bei Bedarf später auch macOS-Schlüsselbund und
  Linux-Secret-Service. Nachteile: letzte Version von 2023 und zusätzliche Abhängigkeiten für die
  anderen Systeme (dbus-java, jkeychain), die unter Windows nicht benutzt werden.
- Microsofts „credential-secure-storage-for-java“ ist nicht mehr gepflegt.

## SQLite und Flyway (Verlaufsdatenbank, Meilenstein 3)

Lokale Bibliotheken, keine Netzverbindung. **Teststand: unter Linux getestet, unter Windows ungetestet.**

| Punkt | Wert |
|---|---|
| SQLite-Treiber | sqlite-jdbc **3.54.1.0** (`org.xerial:sqlite-jdbc`, Apache-2.0), <https://github.com/xerial/sqlite-jdbc> – enthält die nativen SQLite-Bibliotheken u. a. für Windows x64 |
| Verbindung | `SQLiteConfig.enforceForeignKeys(true)`, `setBusyTimeout(10000)`, `SQLiteDataSource` mit `jdbc:sqlite:<datei>` – Code: `persistence/.../Database.java` |
| Migrationen | Flyway **13.13.0** (`org.flywaydb:flyway-core`, Apache-2.0), <https://documentation.red-gate.com/flyway>; die SQLite-Unterstützung steckt in `flyway-core` (kein Zusatzmodul nötig). Aufruf `Flyway.configure().dataSource(ds).locations("classpath:db/migration").load().migrate()` |
| Skripte | `persistence/src/main/resources/db/migration/V<n>__<name>.sql`; bestehende Skripte werden nie geändert, Änderungen kommen als neue Version |
| Zeitstempel | ISO-8601 in UTC als Text, Dauern in Millisekunden |


## JavaFX und Monocle (Desktop-Oberfläche, Meilenstein 4)

Lokale Bibliotheken, keine Netzverbindung. **Teststand: unter Linux getestet (headless und unter Xvfb/GTK),
unter Windows ungetestet.**

| Punkt | Wert |
|---|---|
| JavaFX | OpenJFX **21.0.13** (LTS), Module `javafx-base`, `-graphics`, `-controls`, `-media` von Maven Central (`org.openjfx`, GPL-2.0 mit Classpath Exception), <https://openjfx.io> – Doku: <https://openjfx.io/openjfx-docs/> |
| Einbindung | plattformabhängige Artefakte mit Klassifizierer `win`, `mac`, `mac-aarch64`, `linux`, `linux-aarch64` (gewählt beim Bauen, `app-desktop/build.gradle.kts`); Klassenpfad statt Modulpfad, deshalb Startklasse `de.acf.desktop.Launcher`, die nicht von `Application` erbt |
| Wiedergabe | `javafx.scene.media.Media`/`MediaPlayer`/`MediaView`; laut Doku unterstützt: MP4 mit H.264 (AVC) und AAC – <https://openjfx.io/javadoc/21/javafx.media/javafx/scene/media/package-summary.html>. Unter Linux braucht JavaFX dafür `libavcodec` und ein Audiogerät |
| Dateien/Links öffnen | `Application.getHostServices().showDocument(uri)` – <https://openjfx.io/javadoc/21/javafx.graphics/javafx/application/HostServices.html> |
| Oberflächen-Tests | Monocle **21.0.2** (`org.testfx:openjfx-monocle`, GPL-2.0 mit Classpath Exception), <https://github.com/TestFX/Monocle>, nur im Test-Klassenpfad; Systemeigenschaften `glass.platform=Monocle`, `monocle.platform=Headless`, `prism.order=sw`, `headless.geometry=…` |

## Character Director (neue Figuren mit Claude, Meilenstein 5)

Kein neuer Endpunkt: Es wird dieselbe Messages API mit strukturierter Ausgabe verwendet wie für die
Story (siehe oben, Quelle <https://platform.claude.com/docs/en/build-with-claude/structured-outputs>).
**Teststand: ungetestet gegen die echte API**, nur gegen den Mock-Server.

| Punkt | Wert |
|---|---|
| Wann | nur wenn die Story eine Figur mit `"preset": "neu"` anfordert und keine vorhandene Figur passt (gleicher Name oder Trigramm-Ähnlichkeit der Beschreibung ≥ 0,55, normaler Code) |
| Wie oft | höchstens ein Aufruf pro Lauf für alle neuen Figuren (Zweck „Neue Figuren gestalten“ in der Kostenaufstellung), höchstens 2 neue Figuren pro Story |
| Schema | `figures[]` mit `castId`, `name`, `description`, `personality`, `body`, `age`, `hairStyle`, `top`, `bottom`, `voice` (Aufzählungen) und `colors` (Text `#RRGGBB`) – Code: `ai/.../story/CharacterDirector.java` |
| Grenzen | `max_tokens` 8.000; ungültige Einzelwerte (Farbe, Frisur, Stimme) ersetzt der Code durch sichere Standardwerte |
| Gespeichert | als Figur mit Herkunft „von Claude angelegt“ in `character_presets`; ohne Prompt- oder Antwortinhalte im Log |

## Story-Schema für Claude ab Meilenstein 6

Kein neuer Endpunkt. Das JSON-Schema der strukturierten Ausgabe enthält zusätzlich die Felder `gesture`,
`head`, `toward`, `lookAt` (Dialogzeile) sowie `transition`, `time`, `color` (Szene) und die neuen Werte für
`emotion` und `action`. Alle neuen Felder sind optional; fehlende Regie ergänzt der Scene Director lokal per
Regelwerk. **Ungetestet gegen die echte API** (nur Mock-Server).
