package de.acf.core.story;

/**
 * Zusätzliches animiertes Element einer Szene (Meilenstein 1: "portal").
 *
 * @param type         Art des Elements, z. B. "portal"
 * @param appearAtLine erscheint während dieser Dialogzeile (ab 1); ohne Angabe zu Szenenbeginn
 */
public record Prop(String type, Integer appearAtLine) {
}
