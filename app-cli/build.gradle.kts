// Kommandozeilen-Programm: erzeugt aus einer Story-Datei ein MP4-Video.
plugins {
    application
}

dependencies {
    implementation(project(":render"))
    implementation(libs.picocli)
    runtimeOnly(libs.logback.classic)
}

application {
    mainClass = "de.acf.cli.Main"
    applicationName = "acf"
    applicationDefaultJvmArgs = listOf("-Djava.awt.headless=true", "-Dfile.encoding=UTF-8")
}

// Relative Pfade (samples/..., out/, tools/) beziehen sich auf das Projektverzeichnis.
tasks.named<JavaExec>("run") {
    workingDir = rootDir
    standardInput = System.`in`
}
