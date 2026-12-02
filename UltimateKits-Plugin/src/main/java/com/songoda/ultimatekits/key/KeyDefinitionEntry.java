package com.songoda.ultimatekits.key;

import com.songoda.ultimatekits.api.key.KeyDefinition;
import net.vortexdevelopment.vinject.annotation.yaml.Key;
import net.vortexdevelopment.vinject.annotation.yaml.YamlId;
import org.jspecify.annotations.NonNull;

import java.util.OptionalInt;
import java.util.LinkedHashMap;
import java.util.Map;

public final class KeyDefinitionEntry implements KeyDefinition {

    @YamlId
    private String name;

    @Key("Item Count")
    private int itemCount;

    @Key("Kit Multiplier")
    private int kitMultiplier = 1;

    @Key("Glow")
    private boolean glow;

    @Key("Amount Overrides")
    private Map<String, Integer> amountOverrides = new LinkedHashMap<>();

    public static KeyDefinitionEntry of(String name, int itemCount, int kitMultiplier, boolean glow) {
        KeyDefinitionEntry entry = new KeyDefinitionEntry();
        entry.name = name;
        entry.itemCount = itemCount;
        entry.kitMultiplier = kitMultiplier;
        entry.glow = glow;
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

    @Override
    public boolean glow() {
        return glow;
    }
}
