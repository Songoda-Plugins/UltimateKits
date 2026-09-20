package com.songoda.ultimatekits.key;

import com.songoda.core.vortexcore.vinject.annotation.RegisterReloadHook;
import com.songoda.ultimatekits.api.key.KeyDefinition;
import net.vortexdevelopment.vinject.annotation.yaml.Comment;
import net.vortexdevelopment.vinject.annotation.yaml.Key;
import net.vortexdevelopment.vinject.annotation.yaml.YamlConfiguration;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@RegisterReloadHook
@YamlConfiguration(file = "keys.yml", path = "")
public final class KeysConfig {

    @Key("Keys")
    @Comment({"Key types handed out with /kitadmin key.",
            "Item Count is how many of the kit's rewards the key gives; 0 gives all of them.",
            "Kit Multiplier is how often the kit is rolled.",
            "Glow adds an enchantment glint to the key item."})
    private final Map<String, KeyDefinitionEntry> keys = defaults();

    private static Map<String, KeyDefinitionEntry> defaults() {
        Map<String, KeyDefinitionEntry> defaults = new LinkedHashMap<>();
        defaults.put("Regular", KeyDefinitionEntry.of("Regular", 3, 1, false));
        defaults.put("Ultra", KeyDefinitionEntry.of("Ultra", 0, 1, true));
        defaults.put("Insane", KeyDefinitionEntry.of("Insane", 0, 2, true));
        return defaults;
    }

    public Optional<KeyDefinition> get(String name) {
        if (name == null) {
            return Optional.empty();
        }
        return keys.entrySet().stream()
                .filter(entry -> entry.getKey().equalsIgnoreCase(name))
                .map(entry -> (KeyDefinition) entry.getValue())
                .findFirst();
    }

    public Collection<KeyDefinition> all() {
        return List.copyOf(keys.values());
    }
}
