package de.acf.animation.rig;

import de.acf.core.AcfException;
import de.acf.animation.style.StyleProfile;
import de.acf.core.character.CharacterPreset;

/** Erzeugt das passende Rig zu einem Character-Preset. */
public final class Rigs {

    private Rigs() {
    }

    public static CharacterRig create(CharacterPreset preset) {
        return create(preset, StyleProfile.MODERN);
    }

    /** Rig im Zeichenstil {@code style} (Palette, Linienstärke, Schattierung). */
    public static CharacterRig create(CharacterPreset preset, StyleProfile style) {
        CharacterPreset styled = style.apply(preset);
        return switch (preset.rig()) {
            case CharacterPreset.RIG_HUMAN -> new HumanRig(styled, style.shading());
            case CharacterPreset.RIG_DRONE -> new DroneRig(styled, style.shading());
            default -> throw new AcfException("Unbekannte Rig-Art '" + preset.rig()
                    + "' im Preset '" + preset.id() + "'.");
        };
    }
}
