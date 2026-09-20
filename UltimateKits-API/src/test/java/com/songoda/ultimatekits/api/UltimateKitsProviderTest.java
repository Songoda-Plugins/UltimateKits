package com.songoda.ultimatekits.api;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

class UltimateKitsProviderTest {

    @AfterEach
    void resetProvider() {
        UltimateKitsProvider.unregister();
    }

    @Test
    void getThrowsBeforeRegister() {
        assertThatIllegalStateException().isThrownBy(UltimateKitsProvider::get);
    }

    @Test
    void isAvailableFlipsOnRegisterAndUnregister() {
        assertThat(UltimateKitsProvider.isAvailable()).isFalse();

        UltimateKitsApi api = mockApi();
        UltimateKitsProvider.register(api);
        assertThat(UltimateKitsProvider.isAvailable()).isTrue();

        UltimateKitsProvider.unregister();
        assertThat(UltimateKitsProvider.isAvailable()).isFalse();
    }

    @Test
    void unregisterClearsTheRegisteredInstance() {
        UltimateKitsProvider.register(mockApi());

        UltimateKitsProvider.unregister();

        assertThatIllegalStateException().isThrownBy(UltimateKitsProvider::get);
    }

    @Test
    void getReturnsTheRegisteredInstance() {
        UltimateKitsApi api = mockApi();
        UltimateKitsProvider.register(api);

        assertThat(UltimateKitsProvider.get()).isSameAs(api);
    }

    private static UltimateKitsApi mockApi() {
        return new UltimateKitsApi() {
            @Override
            public com.songoda.ultimatekits.api.kit.KitManager kits() {
                return null;
            }

            @Override
            public com.songoda.ultimatekits.api.block.KitBlockManager kitBlocks() {
                return null;
            }

            @Override
            public com.songoda.ultimatekits.api.cooldown.CooldownManager cooldowns() {
                return null;
            }

            @Override
            public com.songoda.ultimatekits.api.give.KitGiver giver() {
                return null;
            }
        };
    }
}
