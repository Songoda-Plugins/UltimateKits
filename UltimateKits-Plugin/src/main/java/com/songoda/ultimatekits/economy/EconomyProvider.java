package com.songoda.ultimatekits.economy;

import com.songoda.core.vortexcore.hooks.plugin.vault.EconomyHook;
import com.songoda.ultimatekits.config.GeneralSettingsView;
import org.bukkit.OfflinePlayer;

import java.math.BigDecimal;

/**
 * The economy as it is right now. Every call asks the hook again, so an economy that
 * {@link VaultHookListener} hooks after UltimateKits enabled is picked up by the callers that
 * hold this for the life of the server.
 */
public final class EconomyProvider implements Economy {

    private final Economy vault;
    private final Economy none;

    public EconomyProvider(GeneralSettingsView settings) {
        this.vault = new VaultEconomy(settings);
        this.none = new NoEconomy(settings);
    }

    public Economy economy() {
        return EconomyHook.getEconomy().isPresent() ? vault : none;
    }

    @Override
    public boolean isAvailable() {
        return economy().isAvailable();
    }

    @Override
    public BigDecimal balance(OfflinePlayer player) {
        return economy().balance(player);
    }

    @Override
    public boolean withdraw(OfflinePlayer player, BigDecimal amount) {
        return economy().withdraw(player, amount);
    }

    @Override
    public boolean deposit(OfflinePlayer player, BigDecimal amount) {
        return economy().deposit(player, amount);
    }

    @Override
    public String format(BigDecimal amount) {
        return economy().format(amount);
    }
}
