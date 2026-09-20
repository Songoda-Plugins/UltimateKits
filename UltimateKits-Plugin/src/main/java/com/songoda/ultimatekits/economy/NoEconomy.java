package com.songoda.ultimatekits.economy;

import com.songoda.ultimatekits.config.GeneralSettingsView;
import org.bukkit.OfflinePlayer;

import java.math.BigDecimal;

public final class NoEconomy implements Economy {

    private final GeneralSettingsView settings;

    public NoEconomy(GeneralSettingsView settings) {
        this.settings = settings;
    }

    @Override
    public boolean isAvailable() {
        return false;
    }

    @Override
    public BigDecimal balance(OfflinePlayer player) {
        return BigDecimal.ZERO;
    }

    @Override
    public boolean withdraw(OfflinePlayer player, BigDecimal amount) {
        return false;
    }

    @Override
    public boolean deposit(OfflinePlayer player, BigDecimal amount) {
        return false;
    }

    @Override
    public String format(BigDecimal amount) {
        return settings.currencySymbol() + amount.stripTrailingZeros().toPlainString();
    }
}
