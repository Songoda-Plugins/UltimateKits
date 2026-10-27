package com.songoda.ultimatekits.block.decor;

import com.songoda.ultimatekits.api.block.BlockPosition;
import com.songoda.ultimatekits.api.block.DecorFlags;
import com.songoda.ultimatekits.api.block.KitBlock;
import com.songoda.ultimatekits.block.KitBlockEntity;
import com.songoda.ultimatekits.block.KitBlockManagerImpl;
import com.songoda.ultimatekits.block.KitBlockRepository;
import com.songoda.ultimatekits.persistence.WriteQueue;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class DecorLifecycleTest {

    private static final BlockPosition SPAWN = new BlockPosition("world", 10, 64, 20);

    private final KitBlockRepository repository = mock(KitBlockRepository.class);
    private final RecordingDecor holograms = new RecordingDecor(flags -> flags.hologram());
    private final RecordingDecor displayItems = new RecordingDecor(flags -> flags.displayItems());

    private ServerMock server;
    private WorldMock world;
    private KitBlockManagerImpl blocks;
    private DecorLifecycle lifecycle;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        world = server.addSimpleWorld("world");
        when(repository.findAll()).thenReturn(List.of());
        when(repository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(repository.delete(any())).thenReturn(1);
        blocks = new KitBlockManagerImpl(repository, new WriteQueue(Runnable::run));
        lifecycle = new DecorLifecycle(MockBukkit.createMockPlugin(), blocks, List.of(holograms, displayItems));
        blocks.addListener(lifecycle);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void bindInLoadedChunkShowsDecorImmediately() {
        loadChunkOf(SPAWN);

        blocks.bind(SPAWN, "tools");

        assertThat(activePositions()).containsExactly(SPAWN);
        assertThat(holograms.shown).containsExactly(SPAWN);
        assertThat(displayItems.shown).containsExactly(SPAWN);
    }

    @Test
    void blockInUnloadedChunkIsNotActive() {
        unloadChunkOf(SPAWN);
        when(repository.findAll()).thenReturn(List.of(KitBlockEntity.at(SPAWN, "tools")));

        blocks.loadAll();

        assertThat(activePositions()).isEmpty();
        assertThat(holograms.shown).isEmpty();
    }

    /**
     * Design 6.3: the block is kept, but nothing decorates it and nothing about another world's
     * comings and goings reaches it, because its own world is not there to be touched.
     */
    @Test
    void aBlockWhoseWorldIsNotLoadedStaysDormant() {
        BlockPosition inTheNether = new BlockPosition("nether", 0, 64, 0);
        when(repository.findAll()).thenReturn(List.of(KitBlockEntity.at(inTheNether, "tools")));

        blocks.loadAll();
        lifecycle.onKitChanged("tools");
        lifecycle.onReload();
        lifecycle.onWorldUnload(world);

        assertThat(activePositions()).isEmpty();
        assertThat(holograms.shown).isEmpty();
        assertThat(holograms.refreshed).isEmpty();
        assertThat(holograms.hidden).isEmpty();
        assertThat(blocks.getBlock(inTheNether)).isPresent();
    }

    @Test
    void chunkLoadActivatesAndChunkUnloadDeactivates() {
        Chunk chunk = chunkOf(SPAWN);
        unloadChunkOf(SPAWN);
        when(repository.findAll()).thenReturn(List.of(KitBlockEntity.at(SPAWN, "tools")));
        blocks.loadAll();
        holograms.shown.clear();

        world.loadChunk(chunk);
        lifecycle.onChunkLoad(chunk);

        assertThat(activePositions()).containsExactly(SPAWN);
        assertThat(holograms.shown).containsExactly(SPAWN);

        lifecycle.onChunkUnload(chunk);

        assertThat(activePositions()).isEmpty();
        assertThat(holograms.hidden).containsExactly(SPAWN);
    }

    @Test
    void entitiesLoadShowsTheDecorAgainSoAStaleEntityCanBeSweptAway() {
        loadChunkOf(SPAWN);
        blocks.bind(SPAWN, "tools");
        displayItems.shown.clear();

        lifecycle.onEntitiesLoad(chunkOf(SPAWN));

        assertThat(displayItems.shown).containsExactly(SPAWN);
    }

    @Test
    void worldUnloadDeactivatesWithoutRepositoryWrites() {
        loadChunkOf(SPAWN);
        blocks.bind(SPAWN, "tools");
        clearInvocations(repository);

        lifecycle.onWorldUnload(world);

        assertThat(activePositions()).isEmpty();
        assertThat(holograms.hidden).containsExactly(SPAWN);
        assertThat(blocks.getBlock(SPAWN)).isPresent();
        verifyNoInteractions(repository);
    }

    @Test
    void worldLoadBringsItsBlocksBack() {
        loadChunkOf(SPAWN);
        blocks.bind(SPAWN, "tools");
        lifecycle.onWorldUnload(world);
        holograms.shown.clear();

        lifecycle.onWorldLoad(world);

        assertThat(activePositions()).containsExactly(SPAWN);
        assertThat(holograms.shown).containsExactly(SPAWN);
    }

    @Test
    void flagOffHidesThatDecorOnly() {
        loadChunkOf(SPAWN);
        blocks.bind(SPAWN, "tools");
        holograms.shown.clear();
        displayItems.shown.clear();

        blocks.setDecor(SPAWN, new DecorFlags(true, true, false, false));

        assertThat(holograms.shown).containsExactly(SPAWN);
        assertThat(holograms.hidden).isEmpty();
        assertThat(displayItems.shown).isEmpty();
        assertThat(displayItems.hidden).containsExactly(SPAWN);
        assertThat(activePositions()).containsExactly(SPAWN);
    }

    @Test
    void unbindHidesEverything() {
        loadChunkOf(SPAWN);
        blocks.bind(SPAWN, "tools");

        blocks.unbind(SPAWN);

        assertThat(activePositions()).isEmpty();
        assertThat(holograms.hidden).containsExactly(SPAWN);
        assertThat(displayItems.hidden).containsExactly(SPAWN);
    }

    @Test
    void aKitChangeRefreshesOnlyTheBlocksBoundToIt() {
        loadChunkOf(SPAWN);
        blocks.bind(SPAWN, "tools");
        blocks.bind(new BlockPosition("world", 11, 64, 20), "food");

        lifecycle.onKitChanged("tools");

        assertThat(holograms.refreshed).containsExactly(SPAWN);
    }

    @Test
    void shutdownHidesEverythingAndEmptiesTheActiveSet() {
        loadChunkOf(SPAWN);
        blocks.bind(SPAWN, "tools");

        lifecycle.shutdown();

        assertThat(activePositions()).isEmpty();
        assertThat(holograms.hiddenAll).isTrue();
        assertThat(displayItems.hiddenAll).isTrue();
    }

    private List<BlockPosition> activePositions() {
        return lifecycle.activeBlocks().stream().map(KitBlock::position).toList();
    }

    private Chunk chunkOf(BlockPosition position) {
        return world.getChunkAt(position.x() >> 4, position.z() >> 4);
    }

    private void loadChunkOf(BlockPosition position) {
        world.loadChunk(chunkOf(position));
    }

    private void unloadChunkOf(BlockPosition position) {
        world.unloadChunk(chunkOf(position));
    }

    private interface FlagReader {

        boolean read(DecorFlags flags);
    }

    private static final class RecordingDecor implements Decor {

        private final FlagReader flag;
        private final List<BlockPosition> shown = new ArrayList<>();
        private final List<BlockPosition> hidden = new ArrayList<>();
        private final List<BlockPosition> refreshed = new ArrayList<>();
        private boolean hiddenAll;

        private RecordingDecor(FlagReader flag) {
            this.flag = flag;
        }

        @Override
        public boolean enabledFor(KitBlock block) {
            return flag.read(block.decor());
        }

        @Override
        public void show(KitBlock block, Location location) {
            assertThat(location.getWorld()).isNotNull();
            shown.add(block.position());
        }

        @Override
        public void hide(KitBlock block) {
            hidden.add(block.position());
        }

        @Override
        public void refresh(KitBlock block) {
            refreshed.add(block.position());
        }

        @Override
        public void hideAll() {
            hiddenAll = true;
        }
    }
}
