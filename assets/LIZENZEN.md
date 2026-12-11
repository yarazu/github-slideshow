# Lizenzen der Assets

Jedes Bild-, Schrift- und Audio-Asset, das das Projekt mitliefert oder für Videos verwendet,
steht hier mit Herkunft und Lizenz. Neue Assets nur mit Eintrag in dieser Datei.

## Im Repository mitgeliefert

| Asset | Ort | Herkunft | Lizenz |
|---|---|---|---|
| Schrift Nunito ExtraBold und Nunito Black (TTF) | `animation/src/main/resources/fonts/` | Nunito Project Authors, <https://github.com/googlefonts/nunito>; Dateien aus dem npm-Paket `@expo-google-fonts/nunito` 0.4.2 (<https://www.npmjs.com/package/@expo-google-fonts/nunito>) | SIL Open Font License 1.1, Lizenztext: `animation/src/main/resources/fonts/OFL.txt` |
| Figuren Max und NOVA | `animation/src/main/java/de/acf/animation/rig/`, Aussehen in `core/src/main/resources/characters/*.json` | selbst erstellt (im Code gezeichnet) | Teil dieses Projekts |
| Figuren-Bausteine (Frisuren, Körperformen, Altersdarstellung, Ober- und Unterteile) | `animation/src/main/java/de/acf/animation/rig/HumanRig.java`, `HairParts.java`, `HumanBuild.java` | selbst erstellt (im Code gezeichnet, Meilenstein 5) | Teil dieses Projekts |
| Demo-Figuren Lena, Opa Karl, Mia und Demo-Story „Opa Karls Zeitmaschine“ | `demo/m5-figuren/` | selbst erstellt im Character Studio bzw. selbst geschrieben | Teil dieses Projekts |
| Hintergründe Wohnzimmer, Zukunftsstadt, Zeitamt, Portal-Effekt | `animation/src/main/java/de/acf/animation/scene/` | selbst erstellt (im Code gezeichnet) | Teil dieses Projekts |
| Hintergründe Park, Klassenzimmer, Küche, Strand, Büro, Hocker, Tageszeiten-Himmel | `animation/src/main/java/de/acf/animation/scene/` | selbst erstellt (im Code gezeichnet, Meilenstein 6) | Teil dieses Projekts |
| Demo-Story „Die große Bewegungs-Show“ | `demo/m6-animation/` | selbst geschrieben | Teil dieses Projekts |
| Beispielgeschichte „Max und die Zukunft“ | `samples/story-zukunft.json` | selbst geschrieben | Teil dieses Projekts |

Es gibt keine Bilddateien, Musik oder Soundeffekte von Dritten.

## Nicht im Repository, aber zur Erzeugung verwendet

Diese Dateien lädt `scripts/setup-cloud.sh` nach `tools/` (Ordner ist von Git ausgeschlossen)
bzw. installiert der Nutzer laut README selbst. Die mit Piper erzeugte Sprache ist in den
Videos (z. B. `demo/video.mp4`) enthalten.

| Asset / Programm | Herkunft | Lizenz |
|---|---|---|
| Piper (Sprachausgabe), Version 2023.11.14-2 | <https://github.com/rhasspy/piper> | MIT |
| Stimme „thorsten“ (de, low) aus Piper-Release v0.0.2 | Datensatz <https://github.com/thorstenMueller/Thorsten-Voice> | CC0 (laut Model Card der Stimme) |
| Stimme „kerstin“ (de, low) aus Piper-Release v0.0.2 | Datensatz <https://github.com/rhasspy/dataset-voice-kerstin> | CC0 (laut Model Card der Stimme) |
| FFmpeg / FFprobe | <https://ffmpeg.org/> | LGPL/GPL je nach Build; wird nur als externes Programm aufgerufen, nicht mitgeliefert |

Hinweis: Wer andere Stimmen von <https://huggingface.co/rhasspy/piper-voices> verwendet,
muss deren Lizenz in der jeweiligen `MODEL_CARD` prüfen und hier eintragen, bevor damit
erzeugte Videos veröffentlicht werden.
