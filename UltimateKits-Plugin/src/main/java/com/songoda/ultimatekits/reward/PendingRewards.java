package com.songoda.ultimatekits.reward;

import com.songoda.ultimatekits.api.give.GiveSource;
import com.songoda.ultimatekits.api.kit.Kit;
import com.songoda.ultimatekits.api.kit.KitItem;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.UUID;

public interface PendingRewards {

    PendingReward add(UUID playerId, Kit kit, GiveSource source, List<KitItem> rewards);

    boolean deliver(Player player, UUID pendingId);

    void deliverAll(Player player);
}
