package de.acf.core.story;

/**
 * Position einer Figur in einer Szene.
 *
 * @param id       Kennung der Figur ({@link CastMember#id()})
 * @param position horizontale Position im Bild: 0 = linker Rand, 0.5 = Mitte, 1 = rechter Rand
 * @param entrance Auftritt zu Beginn der Szene (Standard: {@link Entrance#NONE})
 */
public record Placement(String id, Double position, Entrance entrance) {

    public Placement {
        entrance = entrance == null ? Entrance.NONE : entrance;
    }
}
