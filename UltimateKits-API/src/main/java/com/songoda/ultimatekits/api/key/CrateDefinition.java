package com.songoda.ultimatekits.api.key;

import org.jetbrains.annotations.NotNull;

import java.util.OptionalInt;

/**
 * A configured crate that can be opened with a matching key.
 */
public interface CrateDefinition {

    /**
     * Returns the crate's display name.
     *
     * @return the crate's name
     */
    @NotNull String name();

    /**
     * Returns how many of this crate a player has, if that count is tracked as a physical item
     * count rather than a virtual balance.
     *
     * @return the crate's item count
     */
    @NotNull OptionalInt itemCount();

    /**
     * Returns the configured reward count for a specific kit, falling back to this crate's default.
     *
     * @param kitKey the kit key
     * @return the kit-specific count, or the default count
     */
    default @NotNull OptionalInt itemCount(@NotNull String kitKey) {
        return itemCount();
    }

    /**
     * Returns how many times the bound kit's rewards are repeated when this crate is opened.
     *
     * @return the crate's kit multiplier
     */
    int kitMultiplier();
}
