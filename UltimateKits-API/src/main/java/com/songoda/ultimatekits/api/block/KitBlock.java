package com.songoda.ultimatekits.api.block;

import org.jetbrains.annotations.NotNull;

/**
 * A world block bound to a kit, acting as a preview, crate or claim point.
 */
public interface KitBlock {

    /**
     * Returns the position of this block in the world.
     *
     * @return the block's position
     */
    @NotNull BlockPosition position();

    /**
     * Returns the key of the kit this block is bound to.
     *
     * @return the bound kit's key
     */
    @NotNull String kitKey();

    /**
     * Returns this block's role.
     *
     * @return the block's type
     */
    @NotNull KitBlockType type();

    /**
     * Returns the decorations shown at this block.
     *
     * @return the block's decoration flags
     */
    @NotNull DecorFlags decor();
}
