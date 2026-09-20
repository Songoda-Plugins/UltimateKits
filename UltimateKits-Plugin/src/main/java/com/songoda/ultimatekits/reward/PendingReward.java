package com.songoda.ultimatekits.reward;

import com.songoda.ultimatekits.api.give.GiveSource;
import com.songoda.ultimatekits.api.kit.KitItem;

import java.util.List;
import java.util.UUID;

public record PendingReward(UUID id, UUID playerId, String kitKey, GiveSource source, List<KitItem> rewards) {

    public PendingReward {
        rewards = List.copyOf(rewards);
    }
}
