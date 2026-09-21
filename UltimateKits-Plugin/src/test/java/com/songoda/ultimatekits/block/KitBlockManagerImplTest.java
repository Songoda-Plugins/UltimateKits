package com.songoda.ultimatekits.block;

import com.songoda.ultimatekits.api.block.BlockPosition;
import com.songoda.ultimatekits.api.block.DecorFlags;
import com.songoda.ultimatekits.api.block.KitBlock;
import com.songoda.ultimatekits.api.block.KitBlockType;
import com.songoda.ultimatekits.persistence.WriteQueue;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

import java.util.ArrayList;
import java.util.List;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

class KitBlockManagerImplTest {

    private static final BlockPosition SPAWN = new BlockPosition("world", 10, 64, 20);
    private static final BlockPosition NEXT_DOOR = new BlockPosition("world", 11, 64, 20);

    private final KitBlockRepository repository = mock(KitBlockRepository.class);
    private Handler logHandler;

    @BeforeEach
    void setUp() {
        when(repository.findAll()).thenReturn(List.of());
        rejectWritesWithoutAPrimaryKey();
    }

    /**
     * The real repository refuses to delete an entity whose primary key is null, so the double
     * must too.
     */
    private void rejectWritesWithoutAPrimaryKey() {
        when(repository.delete(any())).thenAnswer(invocation -> {
            KitBlockEntity entity = invocation.getArgument(0);
            if (entity.getId() == null) {
                throw new IllegalArgumentException("Entity primary key cannot be null for deletion.");
            }
            return 1;
        });
        when(repository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    private KitBlockManagerImpl manager() {
        KitBlockManagerImpl blocks = new KitBlockManagerImpl(repository, new WriteQueue(Runnable::run));
        blocks.loadAll();
        return blocks;
    }

    @Test
    void loadAllIndexesTheStoredBlocksByPosition() {
        when(repository.findAll()).thenReturn(List.of(KitBlockEntity.at(SPAWN, "tools")));

        KitBlockManagerImpl blocks = manager();

        assertThat(blocks.getBlock(SPAWN)).isPresent();
        assertThat(blocks.getBlocks()).hasSize(1);
    }

    @Test
    void bindTwiceOnOnePositionKeepsOneEntityAndOneRow() {
        KitBlockManagerImpl blocks = manager();

        KitBlock first = blocks.bind(SPAWN, "tools");
        KitBlock second = blocks.bind(SPAWN, "weapons");

        assertThat(second).isSameAs(first);
        assertThat(blocks.getBlocks()).hasSize(1);
        assertThat(blocks.getBlock(SPAWN)).map(KitBlock::kitKey).contains("weapons");

        ArgumentCaptor<KitBlockEntity> saved = ArgumentCaptor.forClass(KitBlockEntity.class);
        verify(repository, times(2)).save(saved.capture());
        assertThat(saved.getAllValues()).containsExactly((KitBlockEntity) first, (KitBlockEntity) first);
    }

    @Test
    void bindingOverAnExistingBlockResetsItsTypeAndDecor() {
        KitBlockManagerImpl blocks = manager();
        blocks.bind(SPAWN, "tools");
        blocks.setType(SPAWN, KitBlockType.CRATE);
        blocks.setDecor(SPAWN, new DecorFlags(false, false, false, true));

        KitBlock rebound = blocks.bind(SPAWN, "weapons");

        assertThat(rebound.type()).isEqualTo(KitBlockType.PREVIEW);
        assertThat(rebound.decor()).isEqualTo(DecorFlags.defaults());
    }

    @Test
    void unbindDeletesExactlyThatEntity() {
        KitBlockManagerImpl blocks = manager();
        KitBlock target = blocks.bind(SPAWN, "tools");
        KitBlock neighbour = blocks.bind(NEXT_DOOR, "tools");

        assertThat(blocks.unbind(SPAWN)).isTrue();

        assertThat(blocks.getBlock(SPAWN)).isEmpty();
        assertThat(blocks.getBlocks()).containsExactly(neighbour);
        verify(repository).delete((KitBlockEntity) target);
        verify(repository, never()).delete((KitBlockEntity) neighbour);
    }

    @Test
    void unbindingAnUnboundPositionChangesNothing() {
        KitBlockManagerImpl blocks = manager();

        assertThat(blocks.unbind(SPAWN)).isFalse();

        verify(repository).findAll();
        verifyNoMoreInteractions(repository);
    }

    @Test
    void settingTypeAndDecorUpdatesTheSameEntity() {
        KitBlockManagerImpl blocks = manager();
        KitBlock bound = blocks.bind(SPAWN, "tools");

        blocks.setType(SPAWN, KitBlockType.CLAIM);
        blocks.setDecor(SPAWN, new DecorFlags(false, true, false, true));

        assertThat(bound.type()).isEqualTo(KitBlockType.CLAIM);
        assertThat(bound.decor()).isEqualTo(new DecorFlags(false, true, false, true));
        verify(repository, times(3)).save((KitBlockEntity) bound);
    }

    @Test
    void mutatingAnUnboundPositionIsANoOp() {
        KitBlockManagerImpl blocks = manager();

        blocks.setType(SPAWN, KitBlockType.CLAIM);
        blocks.setDecor(SPAWN, DecorFlags.defaults());

        verify(repository).findAll();
        verifyNoMoreInteractions(repository);
    }

    @Test
    void listenersAreNotifiedWhenBlocksAreBoundChangedAndUnbound() {
        KitBlockManagerImpl blocks = manager();
        KitBlockChangeListener listener = mock(KitBlockChangeListener.class);
        blocks.addListener(listener);

        KitBlock bound = blocks.bind(SPAWN, "tools");
        blocks.setType(SPAWN, KitBlockType.CRATE);
        blocks.bind(SPAWN, "weapons");
        blocks.unbind(SPAWN);

        InOrder order = inOrder(listener);
        order.verify(listener).onBound(bound);
        order.verify(listener, times(2)).onChanged(bound);
        order.verify(listener).onUnbound(bound);
        order.verifyNoMoreInteractions();
    }

    @Test
    void aListenerThatThrowsDoesNotStopTheOthers() {
        KitBlockManagerImpl blocks = manager();
        List<String> seen = new ArrayList<>();
        blocks.addListener(throwingListener());
        blocks.addListener(recordingListener(seen));

        blocks.bind(SPAWN, "tools");

        assertThat(seen).containsExactly("bound");
    }

    /**
     * Design 6.3 from the storage side: a block whose world is missing is handed out exactly as it
     * was stored and nothing writes it back, so the row survives a session the world spent
     * unloaded. Whether it is decorated is {@code DecorLifecycle}'s business.
     */
    @Test
    void aBlockWhoseWorldIsMissingIsKeptAsStoredAndNeverWrittenBack() {
        ServerMock server = MockBukkit.mock();
        try {
            server.addSimpleWorld("world");
            BlockPosition inMissingWorld = new BlockPosition("the_nether", 0, 70, 0);
            KitBlockEntity stored = KitBlockEntity.at(inMissingWorld, "tools");
            stored.setType(KitBlockType.CRATE);
            stored.setDecor(new DecorFlags(false, true, false, true));
            when(repository.findAll()).thenReturn(List.of(stored));

            KitBlockManagerImpl blocks = manager();

            assertThat(blocks.getBlock(inMissingWorld)).hasValueSatisfying(block -> {
                assertThat(block.kitKey()).isEqualTo("tools");
                assertThat(block.type()).isEqualTo(KitBlockType.CRATE);
                assertThat(block.decor()).isEqualTo(new DecorFlags(false, true, false, true));
            });
            assertThat(blocks.getBlocks("tools")).hasSize(1);
            verify(repository).findAll();
            verifyNoMoreInteractions(repository);
        } finally {
            MockBukkit.unmock();
        }
    }

    @Test
    void aFailedSaveLeavesTheBlockBoundInMemory() {
        KitBlockManagerImpl blocks = manager();
        when(repository.save(any())).thenThrow(new IllegalStateException("database down"));

        KitBlock bound = blocks.bind(SPAWN, "tools");

        assertThat(blocks.getBlock(SPAWN)).contains(bound);
    }

    @Test
    void aFailedDeleteStillUnbindsTheBlockInMemory() {
        KitBlockManagerImpl blocks = manager();
        blocks.bind(SPAWN, "tools");
        doThrow(new IllegalStateException("database down")).when(repository).delete(any());

        assertThat(blocks.unbind(SPAWN)).isTrue();

        assertThat(blocks.getBlock(SPAWN)).isEmpty();
    }

    @Test
    void aBoundBlockCarriesAPrimaryKeyBeforeItIsEverWritten() {
        KitBlockManagerImpl blocks = manager();

        KitBlockEntity bound = (KitBlockEntity) blocks.bind(SPAWN, "tools");

        assertThat(bound.getId()).isEqualTo("10:64:20:world");
    }

    @Test
    void unbindingRightAfterBindingStillDeletesTheRowAfterTheInsert() {
        KitBlockManagerImpl blocks = manager();

        KitBlock bound = blocks.bind(SPAWN, "tools");
        assertThat(blocks.unbind(SPAWN)).isTrue();

        InOrder order = inOrder(repository);
        order.verify(repository).save((KitBlockEntity) bound);
        order.verify(repository).delete((KitBlockEntity) bound);
    }

    @Test
    void loadAllCanRunAgainAndTellsListenersWhatChanged() {
        KitBlockManagerImpl blocks = manager();
        KitBlockChangeListener listener = mock(KitBlockChangeListener.class);
        KitBlockEntity stale = KitBlockEntity.at(SPAWN, "tools");
        when(repository.findAll()).thenReturn(List.of(stale));
        blocks.loadAll();
        blocks.addListener(listener);

        KitBlockEntity fresh = KitBlockEntity.at(NEXT_DOOR, "weapons");
        when(repository.findAll()).thenReturn(List.of(fresh));
        blocks.loadAll();

        assertThat(blocks.getBlocks()).containsExactly(fresh);
        InOrder order = inOrder(listener);
        order.verify(listener).onUnbound(stale);
        order.verify(listener).onBound(fresh);
        order.verifyNoMoreInteractions();
    }

    @Test
    void twoRowsAtOnePositionAreReportedRatherThanSilentlyCollapsed() {
        KitBlockEntity first = KitBlockEntity.at(SPAWN, "tools");
        KitBlockEntity duplicate = KitBlockEntity.at(SPAWN, "weapons");
        when(repository.findAll()).thenReturn(List.of(first, duplicate));
        List<String> warnings = captureWarnings();

        KitBlockManagerImpl blocks = manager();

        assertThat(blocks.getBlocks()).hasSize(1);
        assertThat(warnings).hasSize(1);
        assertThat(warnings.get(0)).contains("share the position").contains("tools").contains("weapons");
    }

    @AfterEach
    void detachLogHandler() {
        if (logHandler != null) {
            Logger.getLogger(KitBlockManagerImpl.class.getName()).removeHandler(logHandler);
        }
    }

    private List<String> captureWarnings() {
        List<String> warnings = new ArrayList<>();
        logHandler = new Handler() {
            @Override
            public void publish(LogRecord record) {
                if (record.getLevel() == Level.WARNING) {
                    warnings.add(record.getMessage());
                }
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        };
        Logger.getLogger(KitBlockManagerImpl.class.getName()).addHandler(logHandler);
        return warnings;
    }

    private static KitBlockChangeListener throwingListener() {
        return new KitBlockChangeListener() {
            @Override
            public void onBound(KitBlock block) {
                throw new IllegalStateException("boom");
            }

            @Override
            public void onChanged(KitBlock block) {
                throw new IllegalStateException("boom");
            }

            @Override
            public void onUnbound(KitBlock block) {
                throw new IllegalStateException("boom");
            }
        };
    }

    private static KitBlockChangeListener recordingListener(List<String> seen) {
        return new KitBlockChangeListener() {
            @Override
            public void onBound(KitBlock block) {
                seen.add("bound");
            }

            @Override
            public void onChanged(KitBlock block) {
                seen.add("changed");
            }

            @Override
            public void onUnbound(KitBlock block) {
                seen.add("unbound");
            }
        };
    }
}
