package com.songoda.ultimatekits.reward;

import com.songoda.ultimatekits.api.give.GiveSource;
import com.songoda.ultimatekits.api.kit.Kit;
import com.songoda.ultimatekits.api.kit.KitItem;
import com.songoda.ultimatekits.persistence.WriteQueue;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class PendingRewardsImpl implements PendingRewards {

    private static final Logger LOGGER = Logger.getLogger(PendingRewardsImpl.class.getName());

    private final PendingRewardRepository repository;
    private final RewardBlobCodec codec;
    private final RewardDeliverer deliverer;
    private final WriteQueue writes;
    private final Executor mainThread;
    private final Map<UUID, Owed> owed = new ConcurrentHashMap<>();

    public PendingRewardsImpl(PendingRewardRepository repository, RewardBlobCodec codec,
                              RewardDeliverer deliverer, WriteQueue writes, Executor mainThread) {
        this.repository = repository;
        this.codec = codec;
        this.deliverer = deliverer;
        this.writes = writes;
        this.mainThread = mainThread;
    }

    @Override
    public PendingReward add(UUID playerId, Kit kit, GiveSource source, List<KitItem> rewards) {
        PendingReward reward = new PendingReward(UUID.randomUUID(), playerId, kit.key(), source, rewards);
        PendingRewardEntity entity = new PendingRewardEntity(reward.id(), playerId, kit.key(), source,
                codec.encode(reward.rewards()));
        owed.put(reward.id(), new Owed(entity, reward));
        writes.submit(() -> repository.save(entity),
                () -> "Could not persist the pending reward " + reward.id() + " of kit " + reward.kitKey()
                        + "; it is owed for this session only");
        return reward;
    }

    @Override
    public boolean deliver(Player player, UUID pendingId) {
        Owed claim = owed.remove(pendingId);
        if (claim == null) {
            return false;
        }
        deliverer.deliver(player, claim.reward().kitKey(), claim.reward().rewards());
        writes.submit(() -> repository.delete(claim.entity()),
                () -> "Could not delete the delivered pending reward " + claim.reward().id());
        return true;
    }

    @Override
    public void deliverAll(Player player) {
        owed.values().stream()
                .filter(claim -> claim.reward().playerId().equals(player.getUniqueId()))
                .map(claim -> claim.reward().id())
                .toList()
                .forEach(id -> deliver(player, id));
    }

    /**
     * Reads the rewards a crash left owed to the player and publishes them to the cache on the
     * main thread, so a join can deliver them.
     */
    public CompletableFuture<Void> restore(UUID playerId) {
        return writes.readAfterPendingWrites(() -> repository.findByPlayerUuid(playerId.toString()))
                .thenAcceptAsync(this::cache, mainThread)
                .exceptionally(error -> {
                    LOGGER.log(Level.SEVERE, error, () -> "Could not read the pending rewards of " + playerId
                            + "; they stay in the database and are retried on the next join");
                    return null;
                });
    }

    private void cache(List<PendingRewardEntity> rows) {
        for (PendingRewardEntity row : rows) {
            if (!owed.containsKey(row.pendingIdValue())) {
                restoreRow(row);
            }
        }
    }

    private void restoreRow(PendingRewardEntity row) {
        List<KitItem> rewards;
        try {
            rewards = codec.decode(row.getRewards());
        } catch (RuntimeException e) {
            LOGGER.log(Level.SEVERE, e, () -> "The pending reward " + row.getPendingId() + " of "
                    + row.getPlayerUuid() + " could not be read; the row was left untouched");
            return;
        }
        PendingReward reward = new PendingReward(row.pendingIdValue(), row.playerId(), row.getKitKey(),
                row.getSource(), rewards);
        owed.put(reward.id(), new Owed(row, reward));
    }

    private record Owed(PendingRewardEntity entity, PendingReward reward) {
    }
}
