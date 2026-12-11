package de.acf.core.character;

import de.acf.core.AcfException;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Alle Figuren, die ein Video verwenden kann: die mitgelieferten (Max, NOVA) und die im
 * Character Studio angelegten. Unveränderlich; nach Änderungen neu erzeugen.
 */
public final class CharacterLibrary {

    private final Map<String, CharacterPreset> presets;
    private final java.util.Set<String> builtIn;

    private CharacterLibrary(Map<String, CharacterPreset> presets, java.util.Set<String> builtIn) {
        this.presets = Collections.unmodifiableMap(presets);
        this.builtIn = builtIn;
    }

    /** Nur die mitgelieferten Figuren. */
    public static CharacterLibrary builtIns() {
        Map<String, CharacterPreset> map = new LinkedHashMap<>();
        for (String id : CharacterPresets.BUILT_IN) {
            map.put(id, CharacterPresets.builtIn(id));
        }
        return new CharacterLibrary(map, java.util.Set.copyOf(CharacterPresets.BUILT_IN));
    }

    /** Mitgelieferte plus eigene Figuren; eigene dürfen keine mitgelieferte Kennung verwenden. */
    public static CharacterLibrary of(Collection<CharacterPreset> custom) {
        CharacterLibrary base = builtIns();
        Map<String, CharacterPreset> map = new LinkedHashMap<>(base.presets);
        for (CharacterPreset preset : custom) {
            if (base.builtIn.contains(preset.id())) {
                throw new AcfException("Die Kennung '" + preset.id() + "' ist für eine mitgelieferte Figur reserviert.");
            }
            map.put(preset.id(), preset);
        }
        return new CharacterLibrary(map, base.builtIn);
    }

    /** Neue Bibliothek mit einer zusätzlichen bzw. geänderten eigenen Figur. */
    public CharacterLibrary with(CharacterPreset preset) {
        if (builtIn.contains(preset.id())) {
            throw new AcfException("Die Kennung '" + preset.id() + "' ist für eine mitgelieferte Figur reserviert.");
        }
        Map<String, CharacterPreset> map = new LinkedHashMap<>(presets);
        map.put(preset.id(), preset);
        return new CharacterLibrary(map, builtIn);
    }

    public Optional<CharacterPreset> find(String id) {
        return Optional.ofNullable(presets.get(id));
    }

    /** @throws AcfException mit verständlicher Meldung, wenn es die Figur nicht gibt */
    public CharacterPreset get(String id) {
        CharacterPreset preset = presets.get(id);
        if (preset == null) {
            throw new AcfException("Die Figur '" + id + "' gibt es nicht (weder mitgeliefert noch im Character Studio "
                    + "angelegt). Verfügbar: " + String.join(", ", presets.keySet()) + ".");
        }
        return preset;
    }

    public boolean isBuiltIn(String id) {
        return builtIn.contains(id);
    }

    /** Alle Figuren, mitgelieferte zuerst. */
    public List<CharacterPreset> all() {
        return new ArrayList<>(presets.values());
    }

    /** Eine freie Kennung aus dem Namen ("lena", "lena-2", …). */
    public String freeId(String name) {
        String base = CharacterPresets.slug(name);
        String id = base;
        for (int i = 2; presets.containsKey(id); i++) {
            id = base + "-" + i;
        }
        return id;
    }
}
