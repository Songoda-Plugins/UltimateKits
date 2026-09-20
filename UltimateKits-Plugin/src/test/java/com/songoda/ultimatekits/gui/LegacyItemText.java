package com.songoda.ultimatekits.gui;

import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

/**
 * Writes the name and lore with the legacy string API, which MockBukkit implements; the
 * Adventure bridge the server implementation uses refuses to install outside a real server.
 */
public final class LegacyItemText implements ItemText {

    @Override
    public void name(ItemStack item, String text) {
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(text);
        item.setItemMeta(meta);
    }

    @Override
    public void lore(ItemStack item, List<String> lines) {
        ItemMeta meta = item.getItemMeta();
        meta.setLore(lines);
        item.setItemMeta(meta);
    }

    @Override
    public void prependLore(ItemStack item, List<String> lines) {
        ItemMeta meta = item.getItemMeta();
        List<String> combined = new ArrayList<>(lines);
        if (meta.hasLore()) {
            combined.addAll(meta.getLore());
        }
        meta.setLore(combined);
        item.setItemMeta(meta);
    }

    @Override
    public String nameOf(ItemStack item) {
        ItemMeta meta = item.getItemMeta();
        return meta != null && meta.hasDisplayName() ? meta.getDisplayName() : item.getType().name();
    }
}
