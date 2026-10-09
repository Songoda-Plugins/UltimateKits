package com.songoda.ultimatekits.api.kit;

import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

/**
 * A named grouping of kits, used to organize kit listings.
 */
public interface KitCategory {

    /**
     * Returns the category's unique, machine-readable identifier.
     *
     * @return the category key
     */
    @NotNull String key();

    /**
     * Returns the category's display name.
     *
     * @return the category's display name
     */
    @NotNull String displayName();

    /**
     * Returns the item shown to represent this category in menus.
     *
     * @return the category's icon
     */
    @NotNull ItemStack icon();
}
