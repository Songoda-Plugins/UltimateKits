package com.songoda.ultimatekits.crate;

import com.songoda.core.vortexcore.vinject.annotation.RegisterReloadHook;
import com.songoda.ultimatekits.api.key.CrateDefinition;
import net.vortexdevelopment.vinject.annotation.yaml.Comment;
import net.vortexdevelopment.vinject.annotation.yaml.Key;
import net.vortexdevelopment.vinject.annotation.yaml.YamlConfiguration;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@RegisterReloadHook
@YamlConfiguration(file = "crates.yml", path = "")
public final class CratesConfig {

    @Key("Crates")
    @Comment({"Crate types handed out with /kitadmin crate.",
            "Item Count is how many of the kit's rewards the crate gives; 0 gives all of them.",
            "Kit Multiplier is how often the kit is rolled."})
    private final Map<String, CrateDefinitionEntry> crates = defaults();

    private static Map<String, CrateDefinitionEntry> defaults() {
        Map<String, CrateDefinitionEntry> defaults = new LinkedHashMap<>();
        defaults.put("Regular", CrateDefinitionEntry.of("Regular", 3, 1));
        defaults.put("Ultra", CrateDefinitionEntry.of("Ultra", 0, 1));
        defaults.put("Insane", CrateDefinitionEntry.of("Insane", 0, 2));
        return defaults;
    }

    public Optional<CrateDefinition> get(String name) {
        if (name == null) {
            return Optional.empty();
        }
        return crates.entrySet().stream()
                .filter(entry -> entry.getKey().equalsIgnoreCase(name))
                .map(entry -> (CrateDefinition) entry.getValue())
                .findFirst();
    }

    public Collection<CrateDefinition> all() {
        return List.copyOf(crates.values());
    }
}
