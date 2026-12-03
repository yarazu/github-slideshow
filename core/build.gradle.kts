// Domänenmodell: Story, Szenen, Dialogzeilen, Figuren-Presets, Zeitplan.
// Keine Abhängigkeit zu anderen Modulen oder externen Programmen;
// einzige Bibliothek ist Jackson für das JSON-Austauschformat.
plugins {
    `java-library`
}

dependencies {
    implementation(libs.jackson.databind)
}
