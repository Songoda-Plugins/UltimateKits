package com.songoda.ultimatekits.api.block;

import java.util.Collection;
import java.util.Optional;

/**
 * Owns the world blocks bound to kits.
 */
public interface KitBlockManager {

    /**
     * Returns the kit block at the given position, if one is bound there.
     *
     * @param position the position to look up
     * @return the bound kit block
     */
    Optional<KitBlock> getBlock(BlockPosition position);

    /**
     * Returns every bound kit block.
     *
     * @return all kit blocks
     */
    Collection<KitBlock> getBlocks();

    /**
     * Returns every kit block bound to the given kit.
     *
     * @param kitKey the kit key
     * @return the kit blocks bound to that kit
     */
    Collection<KitBlock> getBlocks(String kitKey);

    /**
     * Binds the given position to a kit as a {@link KitBlockType#PREVIEW} block with default
     * decorations, replacing any existing binding at that position.
     *
     * @param position the position to bind
     * @param kitKey the kit key to bind it to
     * @return the created kit block
     */
    KitBlock bind(BlockPosition position, String kitKey);

    /**
     * Removes the binding at the given position, if any.
     *
     * @param position the position to unbind
     * @return true if a binding was removed
     */
    boolean unbind(BlockPosition position);
}
