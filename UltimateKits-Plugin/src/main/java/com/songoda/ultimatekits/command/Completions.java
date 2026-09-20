package com.songoda.ultimatekits.command;

import com.songoda.ultimatekits.api.kit.Kit;
import org.bukkit.Bukkit;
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

    public static List<String> playersAndAll() {
        List<String> names = new ArrayList<>();
        names.add(TargetPlayers.ALL);
        Bukkit.getOnlinePlayers().stream().map(Player::getName).forEach(names::add);
        return names;
    }
}
