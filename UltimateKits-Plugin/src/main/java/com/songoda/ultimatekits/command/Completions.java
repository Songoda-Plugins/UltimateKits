package com.songoda.ultimatekits.command;

import com.songoda.ultimatekits.Permissions;
import com.songoda.ultimatekits.api.kit.Kit;
import com.songoda.ultimatekits.api.kit.KitManager;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Suggestion lists for the commands. The core filters them by what the sender has typed.
 */
public final class Completions {

    private Completions() {
    }

    public static List<String> kitKeys(Collection<Kit> kits) {
        return kits.stream().map(Kit::key).toList();
    }

    /**
     * Every kit for an admin or the console, only the ones the player may see for anyone else.
     */
    public static List<String> kitKeysFor(CommandSender sender, KitManager kits) {
        if (sender instanceof Player player && !player.hasPermission(Permissions.ADMIN)) {
            return kitKeys(kits.getVisibleKits(player));
        }
        return kitKeys(kits.getKits());
    }

    public static List<String> playersAndAll() {
        List<String> names = new ArrayList<>();
        names.add(TargetPlayers.ALL);
        Bukkit.getOnlinePlayers().stream().map(Player::getName).forEach(names::add);
        return names;
    }
}
