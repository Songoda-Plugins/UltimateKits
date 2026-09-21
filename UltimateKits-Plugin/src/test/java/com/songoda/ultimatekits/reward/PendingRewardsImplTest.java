package com.songoda.ultimatekits.reward;

import com.songoda.ultimatekits.api.give.GiveSource;
import com.songoda.ultimatekits.api.kit.Kit;
import com.songoda.ultimatekits.api.kit.KitItem;
import com.songoda.ultimatekits.kit.ItemCodec;
import com.songoda.ultimatekits.kit.KitDefinition;
import com.songoda.ultimatekits.persistence.WriteQueue;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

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
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class PendingRewardsImplTest {

    private final PendingRewardRepository repository = mock(PendingRewardRepository.class);
    private final RewardDeliverer deliverer = mock(RewardDeliverer.class);
    private final RewardBlobCodec codec = new RewardBlobCodec(new UnusedItemCodec());

    private final Kit kit = new KitDefinition("tools");
    private final UUID playerId = UUID.randomUUID();
    private final Player player = playerWith(playerId);

    private PendingRewardsImpl pending;

    @BeforeEach
    void setUp() {
        rejectWritesWithoutAPrimaryKey();
        pending = new PendingRewardsImpl(repository, codec, deliverer, new WriteQueue(Runnable::run), Runnable::run);
    }

    /**
     * The real repository refuses to delete an entity whose primary key is null, so the double
     * must too: delivering before the insert has landed has to fail here, not in production.
     */
    private void rejectWritesWithoutAPrimaryKey() {
        when(repository.delete(any())).thenAnswer(invocation -> {
            PendingRewardEntity entity = invocation.getArgument(0);
            if (entity.getPendingId() == null) {
                throw new IllegalArgumentException("Entity primary key cannot be null for deletion.");
            }
            return 1;
        });
        when(repository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void deliverTwiceDeliversOnce() {
        PendingReward owed = pending.add(playerId, kit, GiveSource.KEY, List.of(Rewards.command("say hi")));

        assertThat(pending.deliver(player, owed.id())).isTrue();
        assertThat(pending.deliver(player, owed.id())).isFalse();

        verify(deliverer, times(1)).deliver(player, "tools", owed.rewards());
        verify(repository, times(1)).delete(any(PendingRewardEntity.class));
    }

    /**
     * The row only goes once something was really handed over, so a delivery that throws leaves
     * exactly one payout owed rather than one owed and one already given.
     */
    @Test
    void aDeliveryThatThrowsLeavesTheRewardOwed() {
        PendingReward owed = pending.add(playerId, kit, GiveSource.KEY, List.of(Rewards.command("say hi")));
        doThrow(new IllegalStateException("the economy went away")).when(deliverer)
                .deliver(player, "tools", owed.rewards());

        assertThatThrownBy(() -> pending.deliver(player, owed.id()))
                .isInstanceOf(IllegalStateException.class);

        verify(repository, never()).delete(any(PendingRewardEntity.class));
        doNothing().when(deliverer).deliver(player, "tools", owed.rewards());
        assertThat(pending.deliver(player, owed.id())).isTrue();
        verify(repository, times(1)).delete(any(PendingRewardEntity.class));
    }

    @Test
    void deliveringAnUnknownIdDeliversNothing() {
        assertThat(pending.deliver(player, UUID.randomUUID())).isFalse();

        verifyNoInteractions(deliverer);
        verify(repository, never()).delete(any(PendingRewardEntity.class));
    }

    @Test
    void addPersistsOneRowHoldingEveryReward() {
        List<KitItem> rewards = List.of(Rewards.command("say hi"), Rewards.money(12.5));

        PendingReward owed = pending.add(playerId, kit, GiveSource.CRATE, rewards);

        PendingRewardEntity row = savedRow();
        assertThat(row.pendingIdValue()).isEqualTo(owed.id());
        assertThat(row.playerId()).isEqualTo(playerId);
        assertThat(row.getKitKey()).isEqualTo("tools");
        assertThat(row.getSource()).isEqualTo(GiveSource.CRATE);
        assertThat(codec.decode(row.getRewards())).isEqualTo(rewards);
        verify(repository, times(1)).save(any());
    }

    @Test
    void deliverAllDeliversEverythingOwedAndDeletesTheRows() {
        PendingReward first = pending.add(playerId, kit, GiveSource.KEY, List.of(Rewards.command("first")));
        PendingReward second = pending.add(playerId, kit, GiveSource.CRATE, List.of(Rewards.command("second")));

        pending.deliverAll(player);

        verify(deliverer).deliver(player, "tools", first.rewards());
        verify(deliverer).deliver(player, "tools", second.rewards());
        ArgumentCaptor<PendingRewardEntity> deleted = ArgumentCaptor.forClass(PendingRewardEntity.class);
        verify(repository, times(2)).delete(deleted.capture());
        assertThat(deleted.getAllValues()).extracting(PendingRewardEntity::pendingIdValue)
                .containsExactlyInAnyOrder(first.id(), second.id());
        assertThat(pending.deliver(player, first.id())).isFalse();
    }

    @Test
    void deliverAllOnlyTouchesThatPlayersRewards() {
        pending.add(UUID.randomUUID(), kit, GiveSource.KEY, List.of(Rewards.command("someone else")));
        PendingReward mine = pending.add(playerId, kit, GiveSource.KEY, List.of(Rewards.command("mine")));

        pending.deliverAll(player);

        verify(deliverer, times(1)).deliver(any(), any(), any());
        verify(deliverer).deliver(player, "tools", mine.rewards());
        verify(repository, times(1)).delete(any(PendingRewardEntity.class));
    }

    /**
     * A quit delivers and queues the delete; a fast rejoin reads. The queue thread is held shut
     * until the read has had its chance, so a read that skipped the queue sees the row that is
     * still waiting to be deleted and pays the reward a second time.
     */
    @Test
    void aRewardDeliveredOnQuitIsNotPaidAgainOnRejoin() throws Exception {
        Map<String, PendingRewardEntity> rows = backRepositoryWithRealRows();
        CountDownLatch readStarted = new CountDownLatch(1);
        when(repository.findByPlayerUuid(playerId.toString())).thenAnswer(invocation -> {
            List<PendingRewardEntity> snapshot = List.copyOf(rows.values());
            readStarted.countDown();
            return snapshot;
        });
        ExecutorService pool = Executors.newSingleThreadExecutor();
        CountDownLatch release = new CountDownLatch(1);
        try {
            WriteQueue writes = new WriteQueue(pool);
            PendingRewardsImpl owing =
                    new PendingRewardsImpl(repository, codec, deliverer, writes, Runnable::run);
            owing.add(playerId, kit, GiveSource.KEY, List.of(Rewards.command("say hi")));
            writes.submit(() -> {
            }, () -> "drain marker").join();
            assertThat(rows).hasSize(1);

            writes.submit(() -> await(release), () -> "the gate");
            owing.deliverAll(player);
            CompletableFuture<Void> restored = owing.restore(playerId);

            boolean readRanBeforeTheQueueDrained = readStarted.await(200, TimeUnit.MILLISECONDS);
            release.countDown();
            restored.join();
            owing.deliverAll(player);

            verify(deliverer, times(1)).deliver(any(), any(), any());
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
     * observed shows up as a second delivery rather than passing unnoticed.
     */
    private Map<String, PendingRewardEntity> backRepositoryWithRealRows() {
        Map<String, PendingRewardEntity> rows = new ConcurrentHashMap<>();
        when(repository.save(any())).thenAnswer(invocation -> {
            PendingRewardEntity entity = invocation.getArgument(0);
            rows.put(entity.getPendingId(), entity);
            return entity;
        });
        doAnswer(invocation -> {
            PendingRewardEntity entity = invocation.getArgument(0);
            if (entity.getPendingId() == null) {
                throw new IllegalArgumentException("Entity primary key cannot be null for deletion.");
            }
            return rows.remove(entity.getPendingId()) == null ? 0 : 1;
        }).when(repository).delete(any());
        when(repository.findByPlayerUuid(playerId.toString())).thenAnswer(invocation -> List.copyOf(rows.values()));
        return rows;
    }

    @Test
    void restoreBringsBackTheRowsLeftByACrash() {
        List<KitItem> rewards = List.of(Rewards.money(3));
        PendingRewardEntity row = row(UUID.randomUUID(), playerId, "tools", rewards);
        when(repository.findByPlayerUuid(playerId.toString())).thenReturn(List.of(row));

        pending.restore(playerId).join();
        pending.deliverAll(player);

        verify(deliverer).deliver(player, "tools", rewards);
        verify(repository).delete(row);
    }

    @Test
    void aRewardIsStillDeliveredAfterItsKitWasDeleted() {
        List<KitItem> rewards = List.of(Rewards.money(3), Rewards.command("say sorry"));
        PendingRewardEntity row = row(UUID.randomUUID(), playerId, "deleted-kit", rewards);
        when(repository.findByPlayerUuid(playerId.toString())).thenReturn(List.of(row));

        pending.restore(playerId).join();
        pending.deliverAll(player);

        verify(deliverer).deliver(player, "deleted-kit", rewards);
        verify(repository).delete(row);
    }

    /**
     * The read lands on the main thread after the quit, and nothing would evict what it cached.
     */
    @Test
    void rowsReadForAPlayerWhoAlreadyQuitAreDropped() {
        LinkedBlockingQueue<Runnable> mainThread = new LinkedBlockingQueue<>();
        PendingRewardsImpl deferred =
                new PendingRewardsImpl(repository, codec, deliverer, new WriteQueue(Runnable::run), mainThread::add);
        when(repository.findByPlayerUuid(playerId.toString()))
                .thenReturn(List.of(row(UUID.randomUUID(), playerId, "tools", List.of(Rewards.money(3)))));

        CompletableFuture<Void> restored = deferred.restore(playerId);
        deferred.unload(playerId);
        mainThread.forEach(Runnable::run);
        restored.join();
        deferred.deliverAll(player);

        verifyNoInteractions(deliverer);
    }

    @Test
    void unloadForgetsWhatIsOwedWithoutDeletingTheRow() {
        pending.add(playerId, kit, GiveSource.KEY, List.of(Rewards.command("say hi")));

        pending.unload(playerId);
        pending.deliverAll(player);

        verifyNoInteractions(deliverer);
        verify(repository, never()).delete(any(PendingRewardEntity.class));
    }

    @Test
    void restoreIgnoresRewardsAlreadyOwedInMemory() {
        PendingReward owed = pending.add(playerId, kit, GiveSource.KEY, List.of(Rewards.command("say hi")));
        when(repository.findByPlayerUuid(playerId.toString()))
                .thenReturn(List.of(row(owed.id(), playerId, "tools", owed.rewards())));

        pending.restore(playerId).join();
        pending.deliverAll(player);

        verify(deliverer, times(1)).deliver(any(), any(), any());
    }

    @Test
    void aRowThatCannotBeReadIsLeftUntouched() {
        PendingRewardEntity unreadable = new PendingRewardEntity(UUID.randomUUID(), playerId, "tools",
                GiveSource.KEY, new byte[] {0, 0, 0, 9, 0, 0, 0, 0});
        when(repository.findByPlayerUuid(playerId.toString())).thenReturn(List.of(unreadable));

        pending.restore(playerId).join();
        pending.deliverAll(player);

        verifyNoInteractions(deliverer);
        verify(repository, never()).delete(unreadable);
    }

    @Test
    void aFailedReadOfPendingRewardsDoesNotFailTheJoin() {
        when(repository.findByPlayerUuid(playerId.toString())).thenThrow(new IllegalStateException("database down"));

        pending.restore(playerId).join();

        verifyNoInteractions(deliverer);
    }

    @Test
    void aFailedSaveStillOwesTheRewardForThisSession() {
        when(repository.save(any())).thenThrow(new IllegalStateException("database down"));

        PendingReward owed = pending.add(playerId, kit, GiveSource.KEY, List.of(Rewards.command("say hi")));

        assertThat(pending.deliver(player, owed.id())).isTrue();
    }

    @Test
    void anOwedRewardCarriesAPrimaryKeyBeforeItIsEverWritten() {
        PendingReward owed = pending.add(playerId, kit, GiveSource.KEY, List.of(Rewards.command("say hi")));

        assertThat(savedRow().getPendingId()).isEqualTo(owed.id().toString());
    }

    @Test
    void theRowIsInsertedBeforeItIsDeletedEvenWhenDeliveryFollowsImmediately() {
        PendingReward owed = pending.add(playerId, kit, GiveSource.KEY, List.of(Rewards.command("say hi")));

        pending.deliver(player, owed.id());

        InOrder order = inOrder(repository);
        order.verify(repository).save(any(PendingRewardEntity.class));
        order.verify(repository).delete(any(PendingRewardEntity.class));
    }

    @Test
    void restoredRewardsArePublishedThroughTheSuppliedMainThreadExecutor() throws Exception {
        LinkedBlockingQueue<Runnable> mainThread = new LinkedBlockingQueue<>();
        PendingRewardsImpl deferred = new PendingRewardsImpl(repository, codec, deliverer,
                new WriteQueue(Runnable::run), mainThread::add);
        when(repository.findByPlayerUuid(playerId.toString()))
                .thenReturn(List.of(row(UUID.randomUUID(), playerId, "tools", List.of(Rewards.money(1)))));

        CompletableFuture<Void> restored = deferred.restore(playerId);

        Runnable publish = mainThread.poll(5, TimeUnit.SECONDS);
        assertThat(publish).isNotNull();
        deferred.deliverAll(player);
        verifyNoInteractions(deliverer);
        publish.run();
        restored.join();
        deferred.deliverAll(player);
        verify(deliverer).deliver(any(), any(), any());
    }

    private PendingRewardEntity row(UUID pendingId, UUID owner, String kitKey, List<KitItem> rewards) {
        return new PendingRewardEntity(pendingId, owner, kitKey, GiveSource.KEY, codec.encode(rewards));
    }

    private PendingRewardEntity savedRow() {
        ArgumentCaptor<PendingRewardEntity> saved = ArgumentCaptor.forClass(PendingRewardEntity.class);
        verify(repository).save(saved.capture());
        return saved.getValue();
    }

    private static Player playerWith(UUID id) {
        Player player = mock(Player.class);
        when(player.getUniqueId()).thenReturn(id);
        return player;
    }

    private static final class UnusedItemCodec implements ItemCodec {
        @Override
        public byte[] encode(ItemStack item) {
            throw new UnsupportedOperationException("no item rewards in this test");
        }

        @Override
        public ItemStack decode(byte[] bytes) {
            throw new UnsupportedOperationException("no item rewards in this test");
        }
    }
}
