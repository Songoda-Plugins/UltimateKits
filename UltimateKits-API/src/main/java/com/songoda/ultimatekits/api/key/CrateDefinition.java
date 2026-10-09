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
     * Returns how many times the bound kit's rewards are repeated when this crate is opened.
     *
     * @return the crate's kit multiplier
     */
    int kitMultiplier();
}
