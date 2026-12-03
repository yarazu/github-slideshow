package de.acf.core.story;

/**
 * Eine Figur, die in der Geschichte mitspielt.
 *
 * @param id     eindeutige Kennung innerhalb der Story (z. B. "max")
 * @param name   Anzeigename (z. B. "Max")
 * @param preset Kennung des Character-Presets (Aussehen, Stimme), z. B. "max"
 */
public record CastMember(String id, String name, String preset) {
}
