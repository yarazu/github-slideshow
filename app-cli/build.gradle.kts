// Kommandozeilen-Programm: erzeugt aus einer Story-Datei oder einem Thema (mit Claude)
// ein MP4-Video und verwaltet den API-Schlüssel.
plugins {
    application
}

dependencies {
    implementation(project(":render"))
    implementation(project(":ai"))
    implementation(libs.picocli)
    runtimeOnly(libs.logback.classic)
    testImplementation(testFixtures(project(":ai")))
}

application {
    mainClass = "de.acf.cli.Main"
    applicationName = "acf"
    applicationDefaultJvmArgs = listOf("-Djava.awt.headless=true", "-Dfile.encoding=UTF-8")
}

// Relative Pfade (samples/..., out/, tools/, config/) beziehen sich auf das Projektverzeichnis.
tasks.named<JavaExec>("run") {
    workingDir = rootDir
    standardInput = System.`in`
}
