package com.songoda.ultimatekits.economy;

import com.songoda.core.vortexcore.hooks.plugin.vault.EconomyHook;
import com.songoda.core.vortexcore.hooks.plugin.vault.EconomyWrapper;
import com.songoda.ultimatekits.config.GeneralSettingsView;
import org.bukkit.OfflinePlayer;

import java.math.BigDecimal;
import java.util.Optional;

public final class VaultEconomy implements Economy {

    private final GeneralSettingsView settings;

    public VaultEconomy(GeneralSettingsView settings) {
        this.settings = settings;
    }

    @Override
    public boolean isAvailable() {
        return economy().map(EconomyWrapper::isEnabled).orElse(false);
    }

    @Override
    public BigDecimal balance(OfflinePlayer player) {
        return economy().map(wrapper -> BigDecimal.valueOf(wrapper.getBalance(player))).orElse(BigDecimal.ZERO);
    }

    @Override
    public boolean withdraw(OfflinePlayer player, BigDecimal amount) {
        if (amount.signum() <= 0) {
            return false;
        }
        return economy()
                .map(wrapper -> wrapper.withdrawPlayer(player, amount.doubleValue()).transactionSuccess())
                .orElse(false);
    }

    @Override
    public boolean deposit(OfflinePlayer player, BigDecimal amount) {
        if (amount.signum() <= 0) {
            return false;
        }
        return economy()
                .map(wrapper -> wrapper.depositPlayer(player, amount.doubleValue()).transactionSuccess())
                .orElse(false);
    }

    @Override
    public String format(BigDecimal amount) {
        return settings.currencySymbol() + amount.stripTrailingZeros().toPlainString();
    }

    private static Optional<EconomyWrapper> economy() {
        return EconomyHook.getEconomy();
    }
}
