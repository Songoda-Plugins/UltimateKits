package com.songoda.ultimatekits.api.block;

import org.jetbrains.annotations.NotNull;

/**
 * The role a kit block plays: previewing a kit, dispensing crate keys, or granting a claim.
 */
public enum KitBlockType {

    /**
     * Shows information about a kit without giving anything.
     */
    PREVIEW,

    /**
     * Opens a crate for the bound kit.
     */
    CRATE,

    /**
     * Gives the bound kit directly when interacted with.
     */
    CLAIM;

    /**
     * Returns the next type in cycle order, wrapping back to {@link #PREVIEW} after {@link #CLAIM}.
     *
     * @return the next kit block type
     */
    public @NotNull KitBlockType next() {
        KitBlockType[] values = values();
        return values[(ordinal() + 1) % values.length];
    }
}
