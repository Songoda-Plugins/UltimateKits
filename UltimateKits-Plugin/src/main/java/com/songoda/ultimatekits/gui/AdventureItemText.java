package com.songoda.ultimatekits.gui;

import com.songoda.core.compatibility.KnownServerVersions;
import com.songoda.core.compatibility.ServerVersion;
import com.songoda.core.text.AdventureUtils;
import com.songoda.core.text.lang.Lang;
import net.kyori.adventure.text.Component;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

public final class AdventureItemText implements ItemText {

    @Override
    public void name(ItemStack item, String text) {
        AdventureUtils.formatItemName(item, text);
    }

    @Override
    public void lore(ItemStack item, List<String> lines) {
        AdventureUtils.formatItemLore(item, lines);
    }

    /**
     * Goes through components rather than the legacy strings so a reward's own lore keeps its
     * formatting when a line is put in front of it.
     */
    @Override
    public void prependLore(ItemStack item, List<String> lines) {
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return;
        }
        List<Component> combined = new ArrayList<>(AdventureUtils.formatComponent(lines));
        if (meta.hasLore()) {
            combined.addAll(meta.lore());
        }
        meta.lore(combined);
        item.setItemMeta(meta);
    }

    @Override
    public String nameOf(ItemStack item) {
        ItemMeta meta = item.getItemMeta();
        if (meta != null && meta.hasDisplayName()) {
            return AdventureUtils.toMiniMessage(meta.displayName());
        }
        if (meta != null && ServerVersion.isAtLeastVersion(KnownServerVersions.V1_20_5) && meta.hasItemName()) {
            return AdventureUtils.toMiniMessage(meta.itemName());
        }
        return Lang.translateItemName(item.getType());
    }
}
