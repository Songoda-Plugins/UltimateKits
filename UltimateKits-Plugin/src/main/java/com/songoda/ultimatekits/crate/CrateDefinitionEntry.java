package com.songoda.ultimatekits.crate;

import com.songoda.ultimatekits.api.key.CrateDefinition;
import net.vortexdevelopment.vinject.annotation.yaml.Key;
import net.vortexdevelopment.vinject.annotation.yaml.YamlId;

import java.util.OptionalInt;

public final class CrateDefinitionEntry implements CrateDefinition {

    @YamlId
    private String name;

    @Key("Item Count")
    private int itemCount;

    @Key("Kit Multiplier")
    private int kitMultiplier = 1;

    public static CrateDefinitionEntry of(String name, int itemCount, int kitMultiplier) {
        CrateDefinitionEntry entry = new CrateDefinitionEntry();
        entry.name = name;
        entry.itemCount = itemCount;
        entry.kitMultiplier = kitMultiplier;
        return entry;
    }

    @Override
    public String name() {
        return name;
    }

    @Override
    public OptionalInt itemCount() {
        return itemCount <= 0 ? OptionalInt.empty() : OptionalInt.of(itemCount);
    }

    @Override
    public int kitMultiplier() {
        return Math.max(1, kitMultiplier);
    }
}
