package com.songoda.ultimatekits.gui;

import org.bukkit.inventory.ItemStack;

import java.util.List;

/**
 * Writes a name and a lore onto an item. The server implementation goes through Paper's
 * Adventure item API, which MockBukkit cannot serve, so menu models take this seam instead.
 */
public interface ItemText {

    void name(ItemStack item, String text);

    void lore(ItemStack item, List<String> lines);

    void prependLore(ItemStack item, List<String> lines);

    /**
     * The item's own name, or its translated material name when it has none.
     */
    String nameOf(ItemStack item);
}
