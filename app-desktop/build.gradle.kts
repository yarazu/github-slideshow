// Desktop-Oberfläche (JavaFX, Dark Mode): Dashboard, Video Generator, Integrationen,
// Einstellungen. Die Videoerzeugung selbst läuft über den gemeinsamen VideoWorkflow
// (Modul render) in einem Hintergrund-Thread, nie im UI-Thread.
plugins {
    application
}

// JavaFX-Bibliotheken gibt es je Betriebssystem; gewählt wird das System, auf dem gebaut wird.
val javafxPlatform: String = run {
    val os = System.getProperty("os.name").lowercase()
    val arm = System.getProperty("os.arch").lowercase().let { it == "aarch64" || it == "arm64" }
    when {
        os.contains("win") -> "win"
        os.contains("mac") -> if (arm) "mac-aarch64" else "mac"
        else -> if (arm) "linux-aarch64" else "linux"
    }
}
val javafxVersion: String = libs.versions.javafx.get()

dependencies {
    implementation(project(":render"))
    for (module in listOf("base", "graphics", "controls", "media")) {
        implementation("org.openjfx:javafx-$module:$javafxVersion:$javafxPlatform")
    }
    runtimeOnly(libs.logback.classic)
    testImplementation(libs.monocle)
    testImplementation(testFixtures(project(":ai")))
}

application {
    mainClass = "de.acf.desktop.Launcher"
    applicationName = "acf-desktop"
    applicationDefaultJvmArgs = listOf("-Dfile.encoding=UTF-8")
}

// Relative Pfade (samples/, tools/, config/, daten/) beziehen sich auf das Projektverzeichnis.
tasks.named<JavaExec>("run") {
    workingDir = rootDir
}

// Oberflächen-Tests ohne Bildschirm: Monocle (headless) mit Software-Rendering.
tasks.test {
    workingDir = rootDir
    systemProperty("glass.platform", "Monocle")
    systemProperty("monocle.platform", "Headless")
    systemProperty("prism.order", "sw")
    // Virtueller Bildschirm groß genug für das Hauptfenster (1280 × 860).
    systemProperty("headless.geometry", "1600x1200-32")
    systemProperty("java.awt.headless", "true")
}

// Screenshots der Hauptseiten nach docs/screenshots (bedient die App und erzeugt ein echtes Video;
// dauert einige Minuten). Aufruf: ./gradlew :app-desktop:screenshots
tasks.register<Test>("screenshots") {
    description = "Erzeugt Screenshots der Hauptseiten in docs/screenshots."
    group = "documentation"
    testClassesDirs = sourceSets["test"].output.classesDirs
    classpath = sourceSets["test"].runtimeClasspath
    useJUnitPlatform()
    filter { includeTestsMatching("de.acf.desktop.ScreenshotTour") }
    workingDir = rootDir
    systemProperty("glass.platform", "Monocle")
    systemProperty("monocle.platform", "Headless")
    systemProperty("prism.order", "sw")
    systemProperty("headless.geometry", "1600x2800-32")
    systemProperty("java.awt.headless", "true")
    systemProperty("acf.screenshots", rootDir.resolve("docs/screenshots").path)
    testLogging { showStandardStreams = true }
    outputs.upToDateWhen { false }
}
