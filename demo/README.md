# Demo – Meilenstein 1

**Lokaler Test ohne KI-Anbieter.** Erzeugt am 2026-12-03 in der Linux-Cloud-Umgebung aus
`samples/story-zukunft.json`, komplett offline (Sprachausgabe mit Piper, Stimmen thorsten-low
und kerstin-low).

| Datei | Inhalt |
|---|---|
| `video.mp4` | das Video: 101,6 s, 1080x1920, 30 fps, H.264 + AAC, Untertitel eingebrannt |
| `video.srt` | Untertitel (39 Einträge) |
| `qa-report.txt` | automatische Prüfung – alle 13 Prüfungen bestanden |
| `uebersicht.png` | die vier Standbilder bei 20/40/60/80 % der Laufzeit |

Erzeugt mit:

```bash
./gradlew :app-cli:run --args="samples/story-zukunft.json out-demo/ --crf 27"
```

`--crf 27` (statt Standard 20) hält die Datei unter 20 MB; die Standardausgabe hat dieselbe
Bildgröße und Länge, ist aber ca. 32 MB groß und etwas schärfer.

Die technischen Prüfungen ersetzen keine Sichtkontrolle – bitte das Video ansehen.
