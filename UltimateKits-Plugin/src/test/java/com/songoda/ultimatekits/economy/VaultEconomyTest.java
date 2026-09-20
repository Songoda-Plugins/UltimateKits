package com.songoda.ultimatekits.economy;

import com.songoda.core.vortexcore.hooks.plugin.vault.EconomyHook;
import com.songoda.core.vortexcore.hooks.plugin.vault.EconomyWrapper;
import com.songoda.ultimatekits.config.GeneralSettingsView;
import net.milkbowl.vault.economy.EconomyResponse;
import org.bukkit.OfflinePlayer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class VaultEconomyTest {

    private final GeneralSettingsView settings = mock(GeneralSettingsView.class);
    private final OfflinePlayer player = mock(OfflinePlayer.class);
    private final EconomyWrapper wrapper = mock(EconomyWrapper.class);
    private final VaultEconomy economy = new VaultEconomy(settings);

    private MockedStatic<EconomyHook> hook;

    @BeforeEach
    void setUp() {
        hook = mockStatic(EconomyHook.class);
        hook.when(EconomyHook::getEconomy).thenReturn(Optional.empty());
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
    }

    @AfterEach
    void tearDown() {
        hook.close();
    }

    @Test
    void isUnavailableWhileVaultIsMissing() {
        assertThat(economy.isAvailable()).isFalse();
        assertThat(economy.balance(player)).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(economy.withdraw(player, BigDecimal.TEN)).isFalse();
        assertThat(economy.deposit(player, BigDecimal.TEN)).isFalse();
    }

    @Test
    void theEconomyHookIsConsultedOnEveryCallAndNeverCached() {
        economy.isAvailable();
        economy.balance(player);
        economy.withdraw(player, BigDecimal.ONE);
        economy.deposit(player, BigDecimal.ONE);

        hook.verify(EconomyHook::getEconomy, times(4));
    }

    @Test
    void nonPositiveAmountsAreNeverTransacted() {
        vaultIsPresent();

        assertThat(economy.withdraw(player, BigDecimal.ZERO)).isFalse();
        assertThat(economy.deposit(player, BigDecimal.valueOf(-5))).isFalse();

        verify(wrapper, never()).withdrawPlayer(player, 0d);
        verify(wrapper, never()).depositPlayer(player, -5d);
    }

    @Test
    void isAvailableFollowsTheWrapper() {
        vaultIsPresent();

        when(wrapper.isEnabled()).thenReturn(true);
        assertThat(economy.isAvailable()).isTrue();

        when(wrapper.isEnabled()).thenReturn(false);
        assertThat(economy.isAvailable()).isFalse();
    }

    @Test
    void balanceIsReadFromTheWrapper() {
        vaultIsPresent();
        when(wrapper.getBalance(player)).thenReturn(1234.5);

        assertThat(economy.balance(player)).isEqualByComparingTo(BigDecimal.valueOf(1234.5));
    }

    @Test
    void aSuccessfulWithdrawalReportsSuccess() {
        vaultIsPresent();
        when(wrapper.withdrawPlayer(player, 10d)).thenReturn(response(true));

        assertThat(economy.withdraw(player, BigDecimal.TEN)).isTrue();
        verify(wrapper).withdrawPlayer(player, 10d);
    }

    @Test
    void aRefusedWithdrawalReportsFailure() {
        vaultIsPresent();
        when(wrapper.withdrawPlayer(player, 10d)).thenReturn(response(false));

        assertThat(economy.withdraw(player, BigDecimal.TEN)).isFalse();
    }

    @Test
    void aSuccessfulDepositReportsSuccess() {
        vaultIsPresent();
        when(wrapper.depositPlayer(player, 250d)).thenReturn(response(true));

        assertThat(economy.deposit(player, BigDecimal.valueOf(250))).isTrue();
        verify(wrapper).depositPlayer(player, 250d);
    }

    @Test
    void aRefusedDepositReportsFailure() {
        vaultIsPresent();
        when(wrapper.depositPlayer(player, 250d)).thenReturn(response(false));

        assertThat(economy.deposit(player, BigDecimal.valueOf(250))).isFalse();
    }

    @Test
    void formattingUsesTheConfiguredCurrencySymbolNotTheVaultFormatter() {
        vaultIsPresent();
        when(settings.currencySymbol()).thenReturn("€");

        assertThat(economy.format(BigDecimal.valueOf(12.50))).isEqualTo("€12.5");
        verify(wrapper, never()).format(12.5);
    }

    private void vaultIsPresent() {
        hook.when(EconomyHook::getEconomy).thenReturn(Optional.of(wrapper));
    }

    private static EconomyResponse response(boolean success) {
        return new EconomyResponse(0, 0,
                success ? EconomyResponse.ResponseType.SUCCESS : EconomyResponse.ResponseType.FAILURE, null);
    }
}
