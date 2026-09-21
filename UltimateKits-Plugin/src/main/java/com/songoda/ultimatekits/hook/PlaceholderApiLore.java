package com.songoda.ultimatekits.hook;

import me.clip.placeholderapi.PlaceholderAPI;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.List;

/**
 * Resolves PlaceholderAPI placeholders in preview lore. Spec 8: unlike the legacy plugin, spaces
 * are never swapped for underscores first.
 */
public final class PlaceholderApiLore {

    private static final String PLUGIN_NAME = "PlaceholderAPI";

    private PlaceholderApiLore() {
    }

    public static List<String> apply(List<String> lore, Player viewer) {
        if (!Bukkit.getPluginManager().isPluginEnabled(PLUGIN_NAME)) {
            return lore;
        }
        return PlaceholderAPI.setPlaceholders(viewer, lore);
    }
}
