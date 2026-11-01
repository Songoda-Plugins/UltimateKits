package com.songoda.ultimatekits.api.key;

import org.jetbrains.annotations.NotNull;

import java.util.OptionalInt;

/**
 * A configured type of key that can be used to open a kit crate.
 */
public interface KeyDefinition {

    /**
     * Returns the key's display name.
     *
     * @return the key's name
     */
    @NotNull String name();

    /**
     * Returns how many of this key a player has, if that count is tracked as a physical item
     * count rather than a virtual balance.
     *
     * @return the key's item count
     */
    @NotNull OptionalInt itemCount();

    /**
     * Returns the configured reward count for a specific kit, falling back to this key's default.
     *
     * @param kitKey the kit key
     * @return the kit-specific count, or the default count
     */
    default @NotNull OptionalInt itemCount(@NotNull String kitKey) {
        return itemCount();
    }

    /**
     * Returns how many times the bound kit's rewards are repeated when this key is used.
     *
     * @return the key's kit multiplier
     */
    int kitMultiplier();

    /**
     * Returns whether the key's item is shown with an enchantment glint.
     *
     * @return true if the key glows
     */
    boolean glow();
}
