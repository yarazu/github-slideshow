package de.acf.render.workflow;

import de.acf.ai.story.StoryCatalog;
import de.acf.animation.scene.Backgrounds;
import de.acf.animation.scene.PortalProp;
import de.acf.core.character.CharacterLibrary;

import java.util.List;

/** Baut den {@link StoryCatalog} aus dem, was die Render-Pipeline tatsächlich kann. */
public final class StoryCatalogs {

    private StoryCatalogs() {
    }

    /** Katalog mit allen Figuren der Bibliothek (mitgelieferte und eigene). */
    public static StoryCatalog available(CharacterLibrary library) {
        List<StoryCatalog.Option> characters = library.all().stream().map(preset -> new StoryCatalog.Option(
                preset.id(), preset.name() + " – " + preset.appearanceSummary()
                + (preset.personality().isBlank() ? "" : "; Persönlichkeit: " + preset.personality()))).toList();
        List<StoryCatalog.Option> backgrounds = Backgrounds.IDS.stream()
                .map(id -> new StoryCatalog.Option(id, Backgrounds.describe(id))).toList();
        List<StoryCatalog.Option> props = List.of(new StoryCatalog.Option(PortalProp.TYPE,
                "wirbelndes, lila leuchtendes Zeitportal; mit \"appearAtLine\" erscheint es während einer Zeile"));
        return new StoryCatalog("de", characters, backgrounds, props);
    }
}
