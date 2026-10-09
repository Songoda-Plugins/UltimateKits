package com.songoda.ultimatekits.api.block;

import org.jetbrains.annotations.NotNull;

/**
 * Which decorations a kit block displays.
 *
 * @param hologram whether a hologram is shown above the block
 * @param particles whether particle effects are shown around the block
 * @param displayItems whether floating display items are shown around the block
 * @param displayItemOverride whether the block's own display item overrides the kit's default
 */
public record DecorFlags(boolean hologram, boolean particles, boolean displayItems, boolean displayItemOverride) {

    /**
     * Returns the default decorations: hologram, particles and display items enabled, with no
     * display item override.
     *
     * @return default decoration flags
     */
    public static @NotNull DecorFlags defaults() {
        return new DecorFlags(true, true, true, false);
    }
}
