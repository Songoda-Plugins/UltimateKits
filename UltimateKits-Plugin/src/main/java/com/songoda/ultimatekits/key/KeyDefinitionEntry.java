package com.songoda.ultimatekits.key;

import com.songoda.ultimatekits.api.key.KeyDefinition;
import net.vortexdevelopment.vinject.annotation.yaml.Key;
import net.vortexdevelopment.vinject.annotation.yaml.YamlId;

import java.util.OptionalInt;

public final class KeyDefinitionEntry implements KeyDefinition {

    @YamlId
    private String name;

    @Key("Item Count")
    private int itemCount;

    @Key("Kit Multiplier")
    private int kitMultiplier = 1;

    @Key("Glow")
    private boolean glow;

    public static KeyDefinitionEntry of(String name, int itemCount, int kitMultiplier, boolean glow) {
        KeyDefinitionEntry entry = new KeyDefinitionEntry();
        entry.name = name;
        entry.itemCount = itemCount;
        entry.kitMultiplier = kitMultiplier;
        entry.glow = glow;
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

    @Override
    public boolean glow() {
        return glow;
    }
}
