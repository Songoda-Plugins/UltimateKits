package com.songoda.ultimatekits.reward;

import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

public final class PlayerNamePlaceholders {

    private PlayerNamePlaceholders() {
    }

    public static ItemStack apply(ItemStack item, String playerName) {
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return item;
        }
        if (meta.hasDisplayName()) {
            meta.setDisplayName(apply(meta.getDisplayName(), playerName));
        }
        if (meta.hasLore()) {
            meta.setLore(meta.getLore().stream().map(line -> apply(line, playerName)).toList());
        }
        item.setItemMeta(meta);
        return item;
    }

    public static String apply(String text, String playerName) {
        return text.replace("{player}", playerName)
                .replace("{PLAYER}", playerName)
                .replace("<PLAYER>", playerName);
    }
}
