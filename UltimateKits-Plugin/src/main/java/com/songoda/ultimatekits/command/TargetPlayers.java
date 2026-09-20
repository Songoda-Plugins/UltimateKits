package com.songoda.ultimatekits.command;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Turns the recipient argument of an admin give into the players it names.
 */
public final class TargetPlayers {

    public static final String ALL = "all";

    private TargetPlayers() {
    }

    /**
     * Resolves the recipient argument. {@code all} means every online player, anything else is an
     * exact player name.
     *
     * @param argument the recipient argument
     * @return the recipients, or empty when the argument names nobody
     */
    public static Optional<Collection<Player>> resolve(String argument) {
        if (ALL.equalsIgnoreCase(argument)) {
            return Optional.of(List.copyOf(Bukkit.getOnlinePlayers()));
        }
        Player player = Bukkit.getPlayerExact(argument);
        return player == null ? Optional.empty() : Optional.of(List.of(player));
    }
}
