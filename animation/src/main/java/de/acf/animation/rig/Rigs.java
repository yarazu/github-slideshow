package de.acf.animation.rig;

import de.acf.core.AcfException;
import de.acf.core.character.CharacterPreset;

/** Erzeugt das passende Rig zu einem Character-Preset. */
public final class Rigs {

    private Rigs() {
    }

    public static CharacterRig create(CharacterPreset preset) {
        return switch (preset.rig()) {
            case CharacterPreset.RIG_HUMAN -> new HumanRig(preset);
            case CharacterPreset.RIG_DRONE -> new DroneRig(preset);
            default -> throw new AcfException("Unbekannte Rig-Art '" + preset.rig()
                    + "' im Preset '" + preset.id() + "'.");
        };
    }
}
