package com.songoda.ultimatekits.api.cooldown;

import com.songoda.ultimatekits.api.kit.Kit;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

/**
 * Tracks per-player, per-kit cooldowns and single-use claims.
 */
public interface CooldownManager {

    /**
     * Returns the time remaining before the given player may claim the given kit again. For
     * single-use kits this is empty unless the kit has already been claimed.
     *
     * @param playerId the player's unique id
     * @param kit the kit
     * @return the remaining cooldown, or empty if the player may claim now
     */
    Optional<Duration> getRemaining(UUID playerId, Kit kit);

    /**
     * Returns whether the given player's stored claims are still being read. While they are, the
     * other methods answer as if every kit had just been claimed, because the real answer is not
     * known yet.
     *
     * @param playerId the player's unique id
     * @return true if the player's claims have not been read yet
     */
    boolean isLoading(UUID playerId);

    /**
     * Returns whether the given player has ever claimed the given kit.
     *
     * @param playerId the player's unique id
     * @param kit the kit
     * @return true if the kit has been claimed by this player
     */
    boolean hasClaimed(UUID playerId, Kit kit);

    /**
     * Clears the given player's cooldown and claim record for the given kit.
     *
     * @param playerId the player's unique id
     * @param kit the kit
     */
    void reset(UUID playerId, Kit kit);
}
