package com.songoda.ultimatekits.api;

import com.songoda.ultimatekits.api.block.KitBlockManager;
import com.songoda.ultimatekits.api.cooldown.CooldownManager;
import com.songoda.ultimatekits.api.give.KitGiver;
import com.songoda.ultimatekits.api.kit.KitManager;

/**
 * The public entry point into UltimateKits, exposing its kit, kit block, cooldown and give
 * facilities to other plugins.
 */
public interface UltimateKitsApi {

    /**
     * Returns the manager for configured kits and categories.
     *
     * @return the kit manager
     */
    KitManager kits();

    /**
     * Returns the manager for world blocks bound to kits.
     *
     * @return the kit block manager
     */
    KitBlockManager kitBlocks();

    /**
     * Returns the manager for per-player kit cooldowns and claims.
     *
     * @return the cooldown manager
     */
    CooldownManager cooldowns();

    /**
     * Returns the component that performs kit gives.
     *
     * @return the kit giver
     */
    KitGiver giver();

    /**
     * Returns the currently registered API instance.
     *
     * @return the registered API instance
     * @throws IllegalStateException if no instance is registered
     */
    static UltimateKitsApi get() {
        return UltimateKitsProvider.get();
    }
}
