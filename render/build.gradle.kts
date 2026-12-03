// Rendering: Bilder per Pipe an FFmpeg, Untertitel (SRT + eingebrannt),
// Pipeline Story -> MP4, automatischer QA-Check und der Gesamtablauf
// (Thema/Story-Datei -> Story -> Video, mit Protokoll in der Datenbank),
// den Kommandozeile und Desktop-App gemeinsam nutzen.
plugins {
    `java-library`
}

dependencies {
    api(project(":animation"))
    api(project(":audio"))
    api(project(":ai"))
    api(project(":persistence"))
    testImplementation(testFixtures(project(":ai")))
}

// Relative Pfade (samples/…) wie im Programm auf das Projektverzeichnis beziehen.
tasks.test {
    workingDir = rootDir
}
