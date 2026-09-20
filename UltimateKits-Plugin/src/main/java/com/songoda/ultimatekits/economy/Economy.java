package com.songoda.ultimatekits.economy;

import org.bukkit.OfflinePlayer;

import java.math.BigDecimal;

public interface Economy {

    boolean isAvailable();

    BigDecimal balance(OfflinePlayer player);

    boolean withdraw(OfflinePlayer player, BigDecimal amount);

    boolean deposit(OfflinePlayer player, BigDecimal amount);

    String format(BigDecimal amount);
}
