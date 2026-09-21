package com.songoda.ultimatekits.block.decor;

import org.bukkit.Chunk;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.ChunkUnloadEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.event.world.WorldLoadEvent;
import org.bukkit.event.world.WorldUnloadEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import java.util.List;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;

/**
 * Design 6.3 lives in {@link DecorLifecycle}; this only proves that every world event reaches the
 * method that implements it, which is the one thing a listener can get wrong on its own.
 */
class WorldListenerTest {

    private final DecorLifecycle decor = mock(DecorLifecycle.class);

    private ServerMock server;
    private WorldMock world;
    private WorldListener listener;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        world = server.addSimpleWorld("world");
        listener = new WorldListener(decor);
        server.getPluginManager().registerEvents(listener, MockBukkit.createMockPlugin());
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void aLoadedChunkIsHandedToTheLifecycle() {
        Chunk chunk = world.getChunkAt(0, 0);

        server.getPluginManager().callEvent(new ChunkLoadEvent(chunk, false));

        verify(decor).onChunkLoad(chunk);
        verifyNoMoreInteractions(decor);
    }

    /**
     * A chunk's entities arrive after its blocks, and only then can a stale display item from a
     * dead session be swept away.
     */
    @Test
    void loadedEntitiesAreHandedToTheLifecycle() {
        Chunk chunk = world.getChunkAt(1, 0);

        server.getPluginManager().callEvent(new EntitiesLoadEvent(chunk, List.of()));

        verify(decor).onEntitiesLoad(chunk);
        verifyNoMoreInteractions(decor);
    }

    @Test
    void anUnloadedChunkIsHandedToTheLifecycle() {
        Chunk chunk = world.getChunkAt(2, 0);

        server.getPluginManager().callEvent(new ChunkUnloadEvent(chunk, false));

        verify(decor).onChunkUnload(chunk);
        verifyNoMoreInteractions(decor);
    }

    @Test
    void aLoadedWorldIsHandedToTheLifecycle() {
        server.getPluginManager().callEvent(new WorldLoadEvent(world));

        verify(decor).onWorldLoad(world);
        verifyNoMoreInteractions(decor);
    }

    @Test
    void anUnloadedWorldIsHandedToTheLifecycle() {
        server.getPluginManager().callEvent(new WorldUnloadEvent(world));

        verify(decor).onWorldUnload(world);
        verifyNoMoreInteractions(decor);
    }
}
