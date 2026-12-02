package com.songoda.ultimatekits.cooldown;

import com.songoda.ultimatekits.api.cooldown.CooldownManager;
import com.songoda.ultimatekits.api.kit.Kit;
import com.songoda.ultimatekits.persistence.WriteQueue;
import org.jspecify.annotations.NonNull;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class CooldownManagerImpl implements CooldownManager, CooldownRecorder {

    private static final Logger LOGGER = Logger.getLogger(CooldownManagerImpl.class.getName());

    private final CooldownRepository repository;
    private final WriteQueue writes;
    private final Clock clock;
    private final Executor mainThread;
    private final Map<UUID, Map<String, CooldownEntity>> claims = new ConcurrentHashMap<>();
    private final Map<UUID, Object> loading = new ConcurrentHashMap<>();

    public CooldownManagerImpl(CooldownRepository repository, WriteQueue writes, Clock clock, Executor mainThread) {
        this.repository = repository;
        this.writes = writes;
        this.clock = clock;
        this.mainThread = mainThread;
    }

    /**
     * Reads the player's rows off the main thread and publishes them to the cache on it.
     */
    public CompletableFuture<Void> load(UUID playerId) {
        Object token = new Object();
        loading.put(playerId, token);
        return writes.readAfterPendingWrites(() -> repository.findByPlayerUuid(playerId.toString()))
                .thenAcceptAsync(rows -> publish(playerId, token, rows), mainThread)
                .exceptionally(error -> {
                    loading.remove(playerId, token);
                    LOGGER.log(Level.WARNING, error, () -> "Could not load cooldowns for " + playerId
                            + "; the player starts this session without any cooldown");
                    return null;
                });
    }

    public void unload(UUID playerId) {
        loading.remove(playerId);
        claims.remove(playerId);
    }

    /**
     * Drops a kit's claims everywhere. Called when the kit is really deleted, never because a kit
     * failed to load — a malformed kit file must not cost every player their cooldown.
     */
    public void forgetKit(String kitKey) {
        claims.values().forEach(mine -> mine.remove(kitKey));
        writes.submit(() -> repository.deleteByKitKey(kitKey),
                () -> "Could not delete the cooldown rows of the deleted kit " + kitKey);
    }

    @Override
    public boolean isLoading(@NonNull UUID playerId) {
        return loading.containsKey(playerId);
    }

    /**
     * A player whose rows are still in flight is told the whole delay is left: an upper bound is
     * the only honest answer while the real claim time is unknown, and it never reports less.
     */
    @Override
    public @NonNull Optional<Duration> getRemaining(@NonNull UUID playerId, @NonNull Kit kit) {
        if (kit.isSingleUse() || kit.delaySeconds() == 0) {
            return Optional.empty();
        }
        if (isLoading(playerId)) {
            return Optional.of(Duration.ofSeconds(kit.delaySeconds()));
        }
        CooldownEntity claim = claimOf(playerId, kit);
        if (claim == null) {
            return Optional.empty();
        }
        Duration remaining = Duration.ofSeconds(kit.delaySeconds())
                .minus(Duration.between(claim.claimedAtInstant(), clock.instant()));
        return remaining.isNegative() || remaining.isZero() ? Optional.empty() : Optional.of(remaining);
    }

    @Override
    public boolean hasClaimed(@NonNull UUID playerId, @NonNull Kit kit) {
        return isLoading(playerId) || claimOf(playerId, kit) != null;
    }

    @Override
    public void reset(@NonNull UUID playerId, @NonNull Kit kit) {
        Map<String, CooldownEntity> mine = claims.get(playerId);
        CooldownEntity claim = mine == null ? null : mine.remove(kit.key());
        if (claim != null) {
            writes.submit(() -> repository.delete(claim),
                    () -> "Could not delete the cooldown row " + claim.getId());
        }
    }

    @Override
    public void record(UUID playerId, Kit kit, Instant when) {
        Map<String, CooldownEntity> mine = claims.computeIfAbsent(playerId, id -> new ConcurrentHashMap<>());
        CooldownEntity claim = mine.get(kit.key());
        if (claim == null) {
            claim = new CooldownEntity(playerId, kit.key(), when);
            mine.put(kit.key(), claim);
        } else {
            claim.setClaimedAtInstant(when);
        }
        CooldownEntity saved = claim;
        writes.submit(() -> repository.save(saved),
                () -> "Could not save the cooldown row " + saved.getId() + "; it stays in memory for this session");
    }

    /**
     * Rows read for a player who has already quit are discarded: the continuation runs after
     * {@code unload}, and nothing would evict the entry it would otherwise re-insert. A claim
     * recorded while the read was in flight is newer than the row, so it is kept.
     */
    private void publish(UUID playerId, Object token, List<CooldownEntity> rows) {
        if (!loading.remove(playerId, token)) {
            return;
        }
        Map<String, CooldownEntity> mine = claims.computeIfAbsent(playerId, id -> new ConcurrentHashMap<>());
        rows.forEach(row -> mine.putIfAbsent(row.getKitKey(), row));
    }

    private CooldownEntity claimOf(UUID playerId, Kit kit) {
        Map<String, CooldownEntity> mine = claims.get(playerId);
        return mine == null ? null : mine.get(kit.key());
    }
}
