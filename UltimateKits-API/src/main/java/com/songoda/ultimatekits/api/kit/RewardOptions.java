package com.songoda.ultimatekits.api.kit;

import org.bukkit.inventory.ItemStack;

import java.util.Optional;

/**
 * Per-reward presentation and odds, applied on top of a {@link KitItem}.
 *
 * @param chancePercent the chance of this reward being given, out of 100; 0 or lower and 100 or
 *                       higher both mean "always given"
 * @param displayItem an item shown in place of the reward's own icon, if set
 * @param displayName a name shown in place of the reward's own name, if set
 * @param displayLore lore shown in place of the reward's own lore, if set
 */
public record RewardOptions(int chancePercent, Optional<ItemStack> displayItem,
                             Optional<String> displayName, Optional<String> displayLore) {

    /**
     * Returns options with no odds restriction and no display overrides.
     *
     * @return default reward options
     */
    public static RewardOptions defaults() {
        return new RewardOptions(0, Optional.empty(), Optional.empty(), Optional.empty());
    }

    /**
     * Returns whether this reward is always given, i.e. its chance is not strictly between 0 and 100.
     *
     * @return true if the reward is always given
     */
    public boolean alwaysGiven() {
        return chancePercent <= 0 || chancePercent >= 100;
    }
}
