package com.songoda.ultimatekits.reward;

import com.songoda.ultimatekits.api.give.GiveSource;
import com.songoda.ultimatekits.api.kit.Kit;
import com.songoda.ultimatekits.api.kit.KitItem;
import org.bukkit.entity.Player;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;

final class InMemoryPendingRewards implements PendingRewards {

    private final Map<UUID, PendingReward> owed = new LinkedHashMap<>();
    private final BiConsumer<Player, PendingReward> payout;

    InMemoryPendingRewards(BiConsumer<Player, PendingReward> payout) {
        this.payout = payout;
    }

    @Override
    public PendingReward add(UUID playerId, Kit kit, GiveSource source, List<KitItem> rewards) {
        PendingReward reward = new PendingReward(UUID.randomUUID(), playerId, kit.key(), source, rewards);
        owed.put(reward.id(), reward);
        return reward;
    }

    @Override
    public boolean deliver(Player player, UUID pendingId) {
        PendingReward reward = owed.remove(pendingId);
        if (reward == null) {
            return false;
        }
        payout.accept(player, reward);
        return true;
    }

    @Override
    public void deliverAll(Player player) {
        List<UUID> mine = owed.values().stream()
                .filter(reward -> reward.playerId().equals(player.getUniqueId()))
                .map(PendingReward::id)
                .toList();
        mine.forEach(id -> deliver(player, id));
    }
}
