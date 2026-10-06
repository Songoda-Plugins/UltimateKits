package com.songoda.ultimatekits.economy;

import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.server.ServiceRegisterEvent;
import org.bukkit.plugin.PluginManager;

/**
 * The core's {@code EconomyHook} only looks the economy up when it is told to, so this tells it
 * at enable and again whenever an economy registers later. The service is matched by name: its
 * class does not exist on a server without Vault.
 */
public final class VaultHookListener implements Listener {

    private static final String VAULT_ECONOMY = "net.milkbowl.vault.economy.Economy";

    private final Runnable hook;

    public VaultHookListener(Runnable hook) {
        this.hook = hook;
    }

    public void hookIfPresent(PluginManager plugins) {
        if (plugins.isPluginEnabled("Vault")) {
            hook.run();
        }
    }

    @EventHandler
    public void onServiceRegister(ServiceRegisterEvent event) {
        if (event.getProvider().getService().getName().equals(VAULT_ECONOMY)) {
            hook.run();
        }
    }
}
