package com.songoda.ultimatekits.economy;

import com.songoda.core.vortexcore.hooks.plugin.vault.EconomyHook;
import com.songoda.ultimatekits.config.GeneralSettingsView;

public final class EconomyProvider {

    private final Economy vault;
    private final Economy none;

    public EconomyProvider(GeneralSettingsView settings) {
        this.vault = new VaultEconomy(settings);
        this.none = new NoEconomy(settings);
    }

    public Economy economy() {
        return EconomyHook.getEconomy().isPresent() ? vault : none;
    }
}
