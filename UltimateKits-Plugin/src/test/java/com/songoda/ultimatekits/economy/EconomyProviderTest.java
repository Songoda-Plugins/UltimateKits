package com.songoda.ultimatekits.economy;

import com.songoda.core.vortexcore.hooks.plugin.vault.EconomyHook;
import com.songoda.core.vortexcore.hooks.plugin.vault.EconomyWrapper;
import com.songoda.ultimatekits.config.GeneralSettingsView;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;

class EconomyProviderTest {

    private final EconomyProvider provider = new EconomyProvider(mock(GeneralSettingsView.class));
    private final EconomyWrapper wrapper = mock(EconomyWrapper.class);

    private MockedStatic<EconomyHook> hook;

    @BeforeEach
    void setUp() {
        hook = mockStatic(EconomyHook.class);
        hook.when(EconomyHook::getEconomy).thenReturn(Optional.empty());
    }

    @AfterEach
    void tearDown() {
        hook.close();
    }

    @Test
    void fallsBackToNoEconomyWhileVaultIsMissing() {
        assertThat(provider.economy()).isInstanceOf(NoEconomy.class);
    }

    @Test
    void usesTheVaultAdapterWhenTheHookReportsAnEconomy() {
        hook.when(EconomyHook::getEconomy).thenReturn(Optional.of(wrapper));

        assertThat(provider.economy()).isInstanceOf(VaultEconomy.class);
    }

    @Test
    void theActiveEconomyIsReEvaluatedSoAReloadIsPickedUp() {
        assertThat(provider.economy()).isInstanceOf(NoEconomy.class);

        hook.when(EconomyHook::getEconomy).thenReturn(Optional.of(wrapper));
        assertThat(provider.economy()).isInstanceOf(VaultEconomy.class);

        hook.when(EconomyHook::getEconomy).thenReturn(Optional.empty());
        assertThat(provider.economy()).isInstanceOf(NoEconomy.class);

        hook.verify(EconomyHook::getEconomy, times(3));
    }

    @Test
    void theSameAdapterInstanceIsReusedAcrossCalls() {
        hook.when(EconomyHook::getEconomy).thenReturn(Optional.of(wrapper));

        assertThat(provider.economy()).isSameAs(provider.economy());
    }
}
