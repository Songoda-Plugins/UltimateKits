package com.songoda.ultimatekits.economy;

import com.songoda.ultimatekits.config.GeneralSettingsView;
import org.bukkit.OfflinePlayer;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class NoEconomyTest {

    private final GeneralSettingsView settings = mock(GeneralSettingsView.class);
    private final OfflinePlayer player = mock(OfflinePlayer.class);
    private final NoEconomy economy = new NoEconomy(settings);

    @Test
    void isNeverAvailable() {
        assertThat(economy.isAvailable()).isFalse();
    }

    @Test
    void everyBalanceIsZeroAndNoTransactionSucceeds() {
        assertThat(economy.balance(player)).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(economy.withdraw(player, BigDecimal.TEN)).isFalse();
        assertThat(economy.deposit(player, BigDecimal.TEN)).isFalse();
    }

    @Test
    void formattingUsesTheConfiguredCurrencySymbol() {
        when(settings.currencySymbol()).thenReturn("$");

        assertThat(economy.format(BigDecimal.valueOf(250.00))).isEqualTo("$250");
    }
}
