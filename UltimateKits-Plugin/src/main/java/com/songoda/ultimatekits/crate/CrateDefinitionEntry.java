package com.songoda.ultimatekits.crate;

import com.songoda.ultimatekits.api.key.CrateDefinition;
import net.vortexdevelopment.vinject.annotation.yaml.Key;
import net.vortexdevelopment.vinject.annotation.yaml.YamlId;
import org.jspecify.annotations.NonNull;

import java.util.OptionalInt;
import java.util.LinkedHashMap;
import java.util.Map;

public final class CrateDefinitionEntry implements CrateDefinition {

    @YamlId
    private String name;

    @Key("Item Count")
    private int itemCount;

    @Key("Kit Multiplier")
    private int kitMultiplier = 1;

    @Key("Amount Overrides")
    private Map<String, Integer> amountOverrides = new LinkedHashMap<>();

    public static CrateDefinitionEntry of(String name, int itemCount, int kitMultiplier) {
        CrateDefinitionEntry entry = new CrateDefinitionEntry();
        entry.name = name;
        entry.itemCount = itemCount;
        entry.kitMultiplier = kitMultiplier;
        return entry;
    }

    @Override
    public @NonNull String name() {
        return name;
    }

    @Override
    public @NonNull OptionalInt itemCount() {
        return itemCount <= 0 ? OptionalInt.empty() : OptionalInt.of(itemCount);
    }

    @Override
    public @NonNull OptionalInt itemCount(@NonNull String kitKey) {
        Integer override = amountOverrides.entrySet().stream()
                .filter(entry -> entry.getKey().equalsIgnoreCase(kitKey))
                .map(Map.Entry::getValue)
                .findFirst()
                .orElse(null);
        return override == null ? itemCount() : override <= 0 ? OptionalInt.empty() : OptionalInt.of(override);
    }

    @Override
    public int kitMultiplier() {
        return Math.max(1, kitMultiplier);
    }
}
