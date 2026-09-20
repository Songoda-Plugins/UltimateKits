package com.songoda.ultimatekits.api.kit;

import org.bukkit.inventory.ItemStack;

/**
 * A named grouping of kits, used to organize kit listings.
 */
public interface KitCategory {

    /**
     * Returns the category's unique, machine-readable identifier.
     *
     * @return the category key
     */
    String key();

    /**
     * Returns the category's display name.
     *
     * @return the category's display name
     */
    String displayName();

    /**
     * Returns the item shown to represent this category in menus.
     *
     * @return the category's icon
     */
    ItemStack icon();
}
