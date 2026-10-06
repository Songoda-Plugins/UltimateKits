package com.songoda.ultimatekits.economy;

import net.milkbowl.vault.economy.Economy;
import org.bukkit.event.server.ServiceRegisterEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.ServicePriority;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;

import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class VaultHookListenerTest {

    private final AtomicInteger hooked = new AtomicInteger();

    private ServerMock server;
    private Plugin plugin;
    private VaultHookListener listener;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        plugin = MockBukkit.createMockPlugin();
        listener = new VaultHookListener(hooked::incrementAndGet);
        server.getPluginManager().registerEvents(listener, plugin);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void theEconomyIsHookedAtEnableWhenVaultIsThere() {
        MockBukkit.createMockPlugin("Vault");

        listener.hookIfPresent(server.getPluginManager());

        assertThat(hooked).hasValue(1);
    }

    /**
     * The hook names Vault's classes, which do not exist on a server without Vault.
     */
    @Test
    void theEconomyIsNotHookedWithoutVault() {
        listener.hookIfPresent(server.getPluginManager());

        assertThat(hooked).hasValue(0);
    }

    @Test
    void anEconomyRegisteredLaterIsHookedThen() {
        server.getPluginManager().callEvent(new ServiceRegisterEvent(
                new RegisteredServiceProvider<>(Economy.class, mock(Economy.class), ServicePriority.Normal, plugin)));

        assertThat(hooked).hasValue(1);
    }

    @Test
    void anyOtherServiceIsIgnored() {
        server.getPluginManager().callEvent(new ServiceRegisterEvent(
                new RegisteredServiceProvider<>(Runnable.class, () -> { }, ServicePriority.Normal, plugin)));

        assertThat(hooked).hasValue(0);
    }
}
