package com.songoda.ultimatekits.reward;

import com.songoda.ultimatekits.api.give.GiveSource;
import com.songoda.ultimatekits.api.kit.Kit;
import com.songoda.ultimatekits.kit.KitDefinition;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PendingRewardsTest {

    private final List<PendingReward> delivered = new ArrayList<>();
    private final PendingRewards pending = new InMemoryPendingRewards((player, reward) -> delivered.add(reward));

    private final Kit kit = new KitDefinition("tools");

    @Test
    void deliverTwiceDeliversOnce() {
        Player player = playerWith(UUID.randomUUID());
        PendingReward owed = pending.add(player.getUniqueId(), kit, GiveSource.KEY, List.of(Rewards.command("say hi")));

        assertThat(pending.deliver(player, owed.id())).isTrue();
        assertThat(pending.deliver(player, owed.id())).isFalse();
        assertThat(delivered).containsExactly(owed);
    }

    @Test
    void deliveringAnUnknownIdDeliversNothing() {
        Player player = playerWith(UUID.randomUUID());

        assertThat(pending.deliver(player, UUID.randomUUID())).isFalse();
        assertThat(delivered).isEmpty();
    }

    @Test
    void deliverAllDeliversEverythingOwedToThatPlayerOnly() {
        UUID mine = UUID.randomUUID();
        Player player = playerWith(mine);
        PendingReward first = pending.add(mine, kit, GiveSource.KEY, List.of(Rewards.command("first")));
        PendingReward second = pending.add(mine, kit, GiveSource.CRATE, List.of(Rewards.command("second")));
        pending.add(UUID.randomUUID(), kit, GiveSource.KEY, List.of(Rewards.command("someone else")));

        pending.deliverAll(player);

        assertThat(delivered).containsExactly(first, second);
        assertThat(pending.deliver(player, first.id())).isFalse();
    }

    @Test
    void addedRewardsCarryThePlayerKitAndSource() {
        UUID playerId = UUID.randomUUID();

        PendingReward owed = pending.add(playerId, kit, GiveSource.CRATE, List.of(Rewards.money(5)));

        assertThat(owed.playerId()).isEqualTo(playerId);
        assertThat(owed.kitKey()).isEqualTo("tools");
        assertThat(owed.source()).isEqualTo(GiveSource.CRATE);
        assertThat(owed.rewards()).hasSize(1);
    }

    private static Player playerWith(UUID id) {
        Player player = mock(Player.class);
        when(player.getUniqueId()).thenReturn(id);
        return player;
    }
}
