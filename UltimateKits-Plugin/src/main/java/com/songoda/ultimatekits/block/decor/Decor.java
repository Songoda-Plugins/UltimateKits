package com.songoda.ultimatekits.block.decor;

import com.songoda.ultimatekits.api.block.KitBlock;
import org.bukkit.Location;

import java.util.Collection;
import java.util.function.Supplier;

/**
 * One kind of decoration shown at a kit block. Every method runs on the main thread and is given
 * a {@link Location} resolved by the caller, so no implementation keeps a world or a location
 * (design 6.3).
 */
public interface Decor {

    boolean enabledFor(KitBlock block);

    /**
     * Shows this decoration, or brings it up to date if it is already there. Idempotent: calling
     * it twice never leaves two of anything (design 6.4).
     */
    void show(KitBlock block, Location location);

    void hide(KitBlock block);

    /**
     * Updates what an existing decoration shows, without creating one.
     */
    void refresh(KitBlock block);

    void hideAll();

    /**
     * Starts the single repeating task this decoration needs, if any. The supplier hands it the
     * blocks that are currently decorated, so there is one task per decoration type rather than
     * one per block (design 6.8).
     */
    default void start(Supplier<Collection<KitBlock>> active) {
    }

    default void stop() {
    }
}
