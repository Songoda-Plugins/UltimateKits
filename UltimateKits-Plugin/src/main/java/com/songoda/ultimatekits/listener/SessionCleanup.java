package com.songoda.ultimatekits.listener;

import java.util.UUID;

/**
 * Anything holding per-session state for a player, so it can be dropped when the player leaves.
 */
public interface SessionCleanup {

    /**
     * Drops everything held for the player who just left.
     *
     * @param playerId the player who left
     */
    void onSessionEnd(UUID playerId);
}
