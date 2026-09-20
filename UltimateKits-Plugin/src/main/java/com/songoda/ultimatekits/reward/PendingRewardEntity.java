package com.songoda.ultimatekits.reward;

import com.songoda.ultimatekits.api.give.GiveSource;
import lombok.Getter;
import lombok.Setter;
import net.vortexdevelopment.vinject.annotation.database.Column;
import net.vortexdevelopment.vinject.annotation.database.Entity;
import net.vortexdevelopment.vinject.annotation.database.Index;

import java.util.UUID;

@Getter
@Setter
@Entity(table = "pending_rewards")
@Index(name = "idx_uk_pending_rewards_player", columns = {"player_uuid"})
public final class PendingRewardEntity {

    /**
     * The pending id is the primary key, so the row can be deleted before its insert has landed.
     */
    @Column(name = "pending_id", primaryKey = true, nullable = false, length = 36)
    private String pendingId;

    @Column(name = "player_uuid", nullable = false, length = 36)
    private String playerUuid;

    @Column(name = "kit_key", nullable = false, length = 64)
    private String kitKey;

    @Column(name = "source", nullable = false)
    private GiveSource source;

    @Column(name = "rewards", nullable = false)
    private byte[] rewards;

    public PendingRewardEntity() {
    }

    public PendingRewardEntity(UUID pendingId, UUID playerId, String kitKey, GiveSource source, byte[] rewards) {
        this.pendingId = pendingId.toString();
        this.playerUuid = playerId.toString();
        this.kitKey = kitKey;
        this.source = source;
        this.rewards = rewards;
    }

    public UUID pendingIdValue() {
        return UUID.fromString(pendingId);
    }

    public UUID playerId() {
        return UUID.fromString(playerUuid);
    }
}
