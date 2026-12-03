package de.acf.render.workflow;

import de.acf.ai.story.StoryCatalog;
import de.acf.animation.scene.Backgrounds;
import de.acf.animation.scene.PortalProp;
import de.acf.core.character.CharacterPreset;
import de.acf.core.character.CharacterPresets;

import java.util.List;

/** Baut den {@link StoryCatalog} aus dem, was die Render-Pipeline tatsächlich kann. */
public final class StoryCatalogs {

    private StoryCatalogs() {
    }

    public static StoryCatalog available() {
        List<StoryCatalog.Option> characters = CharacterPresets.BUILT_IN.stream().map(id -> {
            CharacterPreset preset = CharacterPresets.builtIn(id);
            String kind = CharacterPreset.RIG_DRONE.equals(preset.rig())
                    ? "schwebende Drohne (kann nicht gehen, schwebt)"
                    : "Mensch";
            return new StoryCatalog.Option(id, preset.name() + " – " + kind + "; " + preset.description());
        }).toList();
        List<StoryCatalog.Option> backgrounds = Backgrounds.IDS.stream()
                .map(id -> new StoryCatalog.Option(id, Backgrounds.describe(id))).toList();
        List<StoryCatalog.Option> props = List.of(new StoryCatalog.Option(PortalProp.TYPE,
                "wirbelndes, lila leuchtendes Zeitportal; mit \"appearAtLine\" erscheint es während einer Zeile"));
        return new StoryCatalog("de", characters, backgrounds, props);
    }
}
