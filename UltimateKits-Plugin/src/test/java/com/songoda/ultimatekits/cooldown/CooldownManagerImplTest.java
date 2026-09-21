package com.songoda.ultimatekits.cooldown;

import com.songoda.ultimatekits.kit.KitDefinition;
import com.songoda.ultimatekits.persistence.WriteQueue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CooldownManagerImplTest {

    private static final Instant NOW = Instant.parse("2026-09-20T12:00:00Z");

    private final CooldownRepository repository = mock(CooldownRepository.class);
    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
    private final UUID playerId = UUID.randomUUID();

    private KitDefinition kit;
    private CooldownManagerImpl cooldowns;

    @BeforeEach
    void setUp() {
        kit = new KitDefinition("tools");
        kit.setDelaySeconds(60);
        rejectWritesWithoutAPrimaryKey(repository);
        cooldowns = new CooldownManagerImpl(repository, new WriteQueue(Runnable::run), clock, Runnable::run);
    }

    /**
     * The real repository refuses to delete an entity whose primary key is null, so the double
     * must too: a manager that writes before its record has an id has to fail here, not in
     * production.
     */
    static void rejectWritesWithoutAPrimaryKey(CooldownRepository repository) {
        when(repository.delete(any())).thenAnswer(invocation -> {
            CooldownEntity entity = invocation.getArgument(0);
            if (entity.getId() == null) {
                throw new IllegalArgumentException("Entity primary key cannot be null for deletion.");
            }
            return 1;
        });
        when(repository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void remainingTimeIsTheDelayMinusTheTimeSinceTheClaim() {
        cooldowns.record(playerId, kit, NOW.minusSeconds(20));

        assertThat(cooldowns.getRemaining(playerId, kit)).contains(Duration.ofSeconds(40));
    }

    @Test
    void thereIsNoRemainingTimeOnceTheDelayHasPassed() {
        cooldowns.record(playerId, kit, NOW.minusSeconds(60));

        assertThat(cooldowns.getRemaining(playerId, kit)).isEmpty();
        assertThat(cooldowns.hasClaimed(playerId, kit)).isTrue();
    }

    @Test
    void anUnclaimedKitHasNoRemainingTime() {
        assertThat(cooldowns.getRemaining(playerId, kit)).isEmpty();
        assertThat(cooldowns.hasClaimed(playerId, kit)).isFalse();
    }

    @Test
    void aKitWithoutADelayNeverHasRemainingTime() {
        kit.setDelaySeconds(0);
        cooldowns.record(playerId, kit, NOW);

        assertThat(cooldowns.getRemaining(playerId, kit)).isEmpty();
        assertThat(cooldowns.hasClaimed(playerId, kit)).isTrue();
    }

    @Test
    void aSingleUseKitHasNoRemainingTimeButCountsAsClaimed() {
        kit.setDelaySeconds(-1);
        cooldowns.record(playerId, kit, NOW);

        assertThat(cooldowns.getRemaining(playerId, kit)).isEmpty();
        assertThat(cooldowns.hasClaimed(playerId, kit)).isTrue();
    }

    @Test
    void recordSavesTheClaimOnce() {
        cooldowns.record(playerId, kit, NOW);

        verify(repository, times(1)).save(any());
    }

    @Test
    void aRecordedClaimCarriesAPrimaryKeyBeforeItIsEverWritten() {
        cooldowns.record(playerId, kit, NOW);

        assertThat(savedEntity(0).getId()).isEqualTo(playerId + ":tools");
    }

    @Test
    void claimingTwiceUpdatesTheSameRow() {
        cooldowns.record(playerId, kit, NOW.minusSeconds(120));
        cooldowns.record(playerId, kit, NOW.minusSeconds(10));

        CooldownEntity first = savedEntity(0);
        assertThat(savedEntity(1)).isSameAs(first);
        assertThat(first.claimedAtInstant()).isEqualTo(NOW.minusSeconds(10));
        assertThat(cooldowns.getRemaining(playerId, kit)).contains(Duration.ofSeconds(50));
    }

    @Test
    void unloadEvictsThePlayersClaims() {
        cooldowns.record(playerId, kit, NOW);

        cooldowns.unload(playerId);

        assertThat(cooldowns.hasClaimed(playerId, kit)).isFalse();
    }

    @Test
    void loadCachesTheRowsOfThatPlayer() {
        when(repository.findByPlayerUuid(playerId.toString()))
                .thenReturn(List.of(new CooldownEntity(playerId, "tools", NOW.minusSeconds(15))));

        cooldowns.load(playerId).join();

        assertThat(cooldowns.hasClaimed(playerId, kit)).isTrue();
        assertThat(cooldowns.getRemaining(playerId, kit)).contains(Duration.ofSeconds(45));
    }

    /**
     * Until the rows arrive the cache cannot tell a player who has never claimed from one who
     * claimed a moment ago, so it answers the way that cannot give a kit away twice, and names the
     * longest wait the kit could possibly impose rather than a shorter one it cannot vouch for.
     */
    @Test
    void aPlayerWhoseRowsAreStillInFlightCountsAsClaimed() throws Exception {
        LinkedBlockingQueue<Runnable> mainThread = new LinkedBlockingQueue<>();
        CooldownManagerImpl deferred =
                new CooldownManagerImpl(repository, new WriteQueue(Runnable::run), clock, mainThread::add);
        when(repository.findByPlayerUuid(playerId.toString())).thenReturn(List.of());

        CompletableFuture<Void> loaded = deferred.load(playerId);

        assertThat(deferred.isLoading(playerId)).isTrue();
        assertThat(deferred.hasClaimed(playerId, kit)).isTrue();
        assertThat(deferred.getRemaining(playerId, kit)).contains(Duration.ofSeconds(60));

        Runnable publish = mainThread.poll(5, TimeUnit.SECONDS);
        assertThat(publish).isNotNull();
        publish.run();
        loaded.join();

        assertThat(deferred.hasClaimed(playerId, kit)).isFalse();
        assertThat(deferred.getRemaining(playerId, kit)).isEmpty();
    }

    @Test
    void aKitWithNoCooldownHasNothingToWaitForEvenWhileTheRowsAreInFlight() {
        LinkedBlockingQueue<Runnable> mainThread = new LinkedBlockingQueue<>();
        CooldownManagerImpl deferred =
                new CooldownManagerImpl(repository, new WriteQueue(Runnable::run), clock, mainThread::add);
        when(repository.findByPlayerUuid(playerId.toString())).thenReturn(List.of());
        KitDefinition free = new KitDefinition("free");

        deferred.load(playerId);

        assertThat(deferred.getRemaining(playerId, free)).isEmpty();
    }

    @Test
    void unloadStopsAPlayerCountingAsLoading() {
        LinkedBlockingQueue<Runnable> mainThread = new LinkedBlockingQueue<>();
        CooldownManagerImpl deferred =
                new CooldownManagerImpl(repository, new WriteQueue(Runnable::run), clock, mainThread::add);
        when(repository.findByPlayerUuid(playerId.toString())).thenReturn(List.of());

        deferred.load(playerId);
        deferred.unload(playerId);

        assertThat(deferred.isLoading(playerId)).isFalse();
        assertThat(deferred.hasClaimed(playerId, kit)).isFalse();
    }

    @Test
    void theCacheIsPublishedThroughTheSuppliedMainThreadExecutor() throws Exception {
        LinkedBlockingQueue<Runnable> mainThread = new LinkedBlockingQueue<>();
        CooldownManagerImpl deferred =
                new CooldownManagerImpl(repository, new WriteQueue(Runnable::run), clock, mainThread::add);
        when(repository.findByPlayerUuid(playerId.toString()))
                .thenReturn(List.of(new CooldownEntity(playerId, "tools", NOW)));

        CompletableFuture<Void> loaded = deferred.load(playerId);

        Runnable publish = mainThread.poll(5, TimeUnit.SECONDS);
        assertThat(publish).isNotNull();
        assertThat(deferred.isLoading(playerId)).isTrue();
        publish.run();
        loaded.join();
        assertThat(deferred.isLoading(playerId)).isFalse();
        assertThat(deferred.hasClaimed(playerId, kit)).isTrue();
    }

    @Test
    void aPlayerWhoQuitWhileTheReadWasInFlightIsNotCached() throws Exception {
        LinkedBlockingQueue<Runnable> mainThread = new LinkedBlockingQueue<>();
        CooldownManagerImpl deferred =
                new CooldownManagerImpl(repository, new WriteQueue(Runnable::run), clock, mainThread::add);
        when(repository.findByPlayerUuid(playerId.toString()))
                .thenReturn(List.of(new CooldownEntity(playerId, "tools", NOW)));

        CompletableFuture<Void> loaded = deferred.load(playerId);
        Runnable publish = mainThread.poll(5, TimeUnit.SECONDS);
        assertThat(publish).isNotNull();
        deferred.unload(playerId);
        publish.run();
        loaded.join();

        assertThat(deferred.hasClaimed(playerId, kit)).isFalse();
    }

    @Test
    void aClaimRecordedWhileTheReadWasInFlightSurvivesTheLoad() throws Exception {
        LinkedBlockingQueue<Runnable> mainThread = new LinkedBlockingQueue<>();
        CooldownManagerImpl deferred =
                new CooldownManagerImpl(repository, new WriteQueue(Runnable::run), clock, mainThread::add);
        KitDefinition other = new KitDefinition("weapons");
        other.setDelaySeconds(30);
        when(repository.findByPlayerUuid(playerId.toString()))
                .thenReturn(List.of(new CooldownEntity(playerId, "weapons", NOW.minusSeconds(120))));

        CompletableFuture<Void> loaded = deferred.load(playerId);
        Runnable publish = mainThread.poll(5, TimeUnit.SECONDS);
        assertThat(publish).isNotNull();
        deferred.record(playerId, kit, NOW.minusSeconds(20));
        publish.run();
        loaded.join();

        assertThat(deferred.getRemaining(playerId, kit)).contains(Duration.ofSeconds(40));
        assertThat(deferred.hasClaimed(playerId, other)).isTrue();
    }

    @Test
    void aClaimRecordedWhileTheReadWasInFlightIsNotOverwrittenByItsOlderRow() throws Exception {
        LinkedBlockingQueue<Runnable> mainThread = new LinkedBlockingQueue<>();
        CooldownManagerImpl deferred =
                new CooldownManagerImpl(repository, new WriteQueue(Runnable::run), clock, mainThread::add);
        when(repository.findByPlayerUuid(playerId.toString()))
                .thenReturn(List.of(new CooldownEntity(playerId, "tools", NOW.minusSeconds(120))));

        CompletableFuture<Void> loaded = deferred.load(playerId);
        Runnable publish = mainThread.poll(5, TimeUnit.SECONDS);
        assertThat(publish).isNotNull();
        deferred.record(playerId, kit, NOW.minusSeconds(20));
        publish.run();
        loaded.join();

        assertThat(deferred.getRemaining(playerId, kit)).contains(Duration.ofSeconds(40));
    }

    /**
     * An admin reset queues the delete; a fast rejoin reads. The queue thread is held shut until
     * the read has had its chance, so a read that skipped the queue sees the row the reset has
     * not removed yet and restores a cooldown that was cleared.
     */
    @Test
    void aResetIsNotUndoneByARejoinThatReadsBeforeItWasApplied() throws Exception {
        Map<String, CooldownEntity> rows = backRepositoryWithRealRows();
        CountDownLatch readStarted = new CountDownLatch(1);
        when(repository.findByPlayerUuid(playerId.toString())).thenAnswer(invocation -> {
            List<CooldownEntity> snapshot = List.copyOf(rows.values());
            readStarted.countDown();
            return snapshot;
        });
        ExecutorService pool = Executors.newSingleThreadExecutor();
        CountDownLatch release = new CountDownLatch(1);
        try {
            WriteQueue writes = new WriteQueue(pool);
            CooldownManagerImpl claiming = new CooldownManagerImpl(repository, writes, clock, Runnable::run);
            claiming.record(playerId, kit, NOW.minusSeconds(20));
            writes.submit(() -> {
            }, () -> "drain marker").join();
            assertThat(rows).hasSize(1);

            writes.submit(() -> await(release), () -> "the gate");
            claiming.reset(playerId, kit);
            claiming.unload(playerId);
            CompletableFuture<Void> loaded = claiming.load(playerId);

            boolean readRanBeforeTheQueueDrained = readStarted.await(200, TimeUnit.MILLISECONDS);
            release.countDown();
            loaded.join();

            assertThat(claiming.hasClaimed(playerId, kit)).isFalse();
            assertThat(rows).isEmpty();
            assertThat(readRanBeforeTheQueueDrained).isFalse();
        } finally {
            release.countDown();
            pool.shutdown();
            assertThat(pool.awaitTermination(5, TimeUnit.SECONDS)).isTrue();
        }
    }

    private static void await(CountDownLatch release) {
        try {
            assertThat(release.await(5, TimeUnit.SECONDS)).isTrue();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /**
     * A stub that actually holds the rows, so a read that runs before the delete it should have
     * observed shows up as a restored cooldown rather than passing unnoticed.
     */
    private Map<String, CooldownEntity> backRepositoryWithRealRows() {
        Map<String, CooldownEntity> rows = new ConcurrentHashMap<>();
        when(repository.save(any())).thenAnswer(invocation -> {
            CooldownEntity entity = invocation.getArgument(0);
            rows.put(entity.getId(), entity);
            return entity;
        });
        doAnswer(invocation -> {
            CooldownEntity entity = invocation.getArgument(0);
            if (entity.getId() == null) {
                throw new IllegalArgumentException("Entity primary key cannot be null for deletion.");
            }
            return rows.remove(entity.getId()) == null ? 0 : 1;
        }).when(repository).delete(any());
        return rows;
    }

    @Test
    void aFailedSaveLeavesTheClaimInMemory() {
        when(repository.save(any())).thenThrow(new IllegalStateException("database down"));

        cooldowns.record(playerId, kit, NOW.minusSeconds(20));

        assertThat(cooldowns.getRemaining(playerId, kit)).contains(Duration.ofSeconds(40));
    }

    @Test
    void aFailedLoadLeavesThePlayerWithoutCooldownsRatherThanFailing() {
        when(repository.findByPlayerUuid(playerId.toString())).thenThrow(new IllegalStateException("database down"));

        cooldowns.load(playerId).join();

        assertThat(cooldowns.hasClaimed(playerId, kit)).isFalse();
    }

    @Test
    void resetClearsTheClaimAndDeletesItsRow() {
        cooldowns.record(playerId, kit, NOW);
        CooldownEntity row = savedEntity(0);

        cooldowns.reset(playerId, kit);

        assertThat(cooldowns.hasClaimed(playerId, kit)).isFalse();
        verify(repository).delete(row);
    }

    @Test
    void aFailedDeleteStillClearsTheClaimFromMemory() {
        cooldowns.record(playerId, kit, NOW);
        doThrow(new IllegalStateException("database down")).when(repository).delete(any());

        cooldowns.reset(playerId, kit);

        assertThat(cooldowns.hasClaimed(playerId, kit)).isFalse();
    }

    @Test
    void aFailedKitForgetStillClearsTheCache() {
        cooldowns.record(playerId, kit, NOW);
        doThrow(new IllegalStateException("database down")).when(repository).deleteByKitKey("tools");

        cooldowns.forgetKit("tools");

        assertThat(cooldowns.hasClaimed(playerId, kit)).isFalse();
    }

    @Test
    void resettingAnUnclaimedKitTouchesNothing() {
        cooldowns.reset(playerId, kit);

        verify(repository, never()).delete(any(CooldownEntity.class));
    }

    @Test
    void forgettingADeletedKitClearsItsRowsAndEveryPlayersCache() {
        KitDefinition other = new KitDefinition("weapons");
        other.setDelaySeconds(30);
        cooldowns.record(playerId, kit, NOW);
        cooldowns.record(playerId, other, NOW);

        cooldowns.forgetKit("tools");

        assertThat(cooldowns.hasClaimed(playerId, kit)).isFalse();
        assertThat(cooldowns.hasClaimed(playerId, other)).isTrue();
        verify(repository).deleteByKitKey("tools");
        verify(repository, never()).deleteByKitKey("weapons");
    }

    @Test
    void aKitThatMerelyFailedToLoadKeepsItsRows() {
        when(repository.findByPlayerUuid(playerId.toString()))
                .thenReturn(List.of(new CooldownEntity(playerId, "unreadable-kit", NOW)));

        cooldowns.load(playerId).join();

        verify(repository, never()).delete(any(CooldownEntity.class));
        verify(repository, never()).deleteByKitKey(any());
    }

    @Test
    void aRowForAKitThatIsNoLongerLoadedIsIgnoredOnRead() {
        when(repository.findByPlayerUuid(playerId.toString()))
                .thenReturn(List.of(new CooldownEntity(playerId, "gone", NOW)));
        cooldowns.load(playerId).join();

        assertThat(cooldowns.hasClaimed(playerId, kit)).isFalse();
        assertThat(cooldowns.getRemaining(playerId, kit)).isEmpty();
    }

    private CooldownEntity savedEntity(int invocation) {
        ArgumentCaptor<CooldownEntity> saved = ArgumentCaptor.forClass(CooldownEntity.class);
        verify(repository, atLeastOnce()).save(saved.capture());
        return saved.getAllValues().get(invocation);
    }
}
