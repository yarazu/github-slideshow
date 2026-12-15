# Claude als Figur

**Lokaler Test ohne KI-Anbieter.** Erzeugt am 2026-12-15 in der Linux-Cloud-Umgebung, komplett offline
(Sprachausgabe mit Piper, Stimmen thorsten-low für Claude und kerstin-low für Mia).

Die Figur „Claude“ als warmer Werkstatt-Bibliothekar: Ringelpulli in Terrakotta, cremefarbene Haut wie Papier,
erdige Töne statt Tech-Blau – bewusst kein Roboter.

| Datei | Inhalt |
|---|---|
| `figur-claude.json` | die Figur (Format 2), importierbar mit `figuren importieren` |
| `story.json` | Kurzgeschichte „Claude stellt sich vor“ mit Claude und Mia (6 Szenen) |
| `video.mp4` | das Video: 88,7 s, 1080x1920, 30 fps, H.264 + AAC, Untertitel eingebrannt |
| `video.srt` | Untertitel (40 Einträge) |
| `qa-report.txt` | automatische Prüfung – alle 13 Prüfungen bestanden |
| `kontaktbogen.png` | 10 Standbilder (2 s bis 82 s), angesehen: Figur sichtbar und in Bewegung |

Erzeugt mit:

```bash
./gradlew :app-cli:run --args="figuren importieren demo/claude-figur/figur-claude.json demo/m6-animation/figur-mia.json"
./gradlew :app-cli:run --args="demo/claude-figur/story.json out-claude/ --crf 27"
```

Die technischen Prüfungen ersetzen keine Sichtkontrolle – bitte das Video ansehen.
