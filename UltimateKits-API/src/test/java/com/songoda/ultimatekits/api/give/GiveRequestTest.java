package com.songoda.ultimatekits.api.give;

import com.songoda.ultimatekits.api.kit.Kit;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.OptionalInt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

@ExtendWith(MockitoExtension.class)
class GiveRequestTest {

    @Mock
    private Player player;

    @Mock
    private Kit kit;

    @Test
    void claimDefaultsToUnlimitedSingleIgnoringNothing() {
        GiveRequest request = GiveRequest.claim(player, kit);

        assertThat(request.source()).isEqualTo(GiveSource.CLAIM);
        assertThat(request.itemLimit()).isEmpty();
        assertThat(request.multiplier()).isEqualTo(1);
        assertThat(request.ignoreCooldown()).isFalse();
        assertThat(request.ignoreInventorySpace()).isFalse();
        assertThat(request.ignorePermission()).isFalse();
    }

    @Test
    void purchaseDefaultsMirrorClaimWithPurchaseSource() {
        GiveRequest request = GiveRequest.purchase(player, kit);

        assertThat(request.source()).isEqualTo(GiveSource.PURCHASE);
        assertThat(request.itemLimit()).isEmpty();
        assertThat(request.multiplier()).isEqualTo(1);
        assertThat(request.ignoreCooldown()).isFalse();
        assertThat(request.ignoreInventorySpace()).isFalse();
        assertThat(request.ignorePermission()).isFalse();
    }

    @Test
    void forcedIgnoresPermissionAndCooldown() {
        GiveRequest request = GiveRequest.forced(player, kit, GiveSource.STARTER);

        assertThat(request.source()).isEqualTo(GiveSource.STARTER);
        assertThat(request.ignorePermission()).isTrue();
        assertThat(request.ignoreCooldown()).isTrue();
    }

    @Test
    void rejectsMultiplierBelowOne() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> GiveRequest.claim(player, kit).withMultiplier(0));
    }

    @Test
    void rejectsItemLimitBelowOne() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> GiveRequest.claim(player, kit).withItemLimit(0));
    }

    @Test
    void withItemLimitKeepsOtherFields() {
        GiveRequest request = GiveRequest.forced(player, kit, GiveSource.COMMAND)
                .withMultiplier(3)
                .withIgnoreInventorySpace();

        GiveRequest limited = request.withItemLimit(5);

        assertThat(limited.itemLimit()).isEqualTo(OptionalInt.of(5));
        assertThat(limited.player()).isSameAs(request.player());
        assertThat(limited.kit()).isSameAs(request.kit());
        assertThat(limited.source()).isEqualTo(request.source());
        assertThat(limited.multiplier()).isEqualTo(request.multiplier());
        assertThat(limited.ignoreCooldown()).isEqualTo(request.ignoreCooldown());
        assertThat(limited.ignoreInventorySpace()).isEqualTo(request.ignoreInventorySpace());
        assertThat(limited.ignorePermission()).isEqualTo(request.ignorePermission());
    }
}
