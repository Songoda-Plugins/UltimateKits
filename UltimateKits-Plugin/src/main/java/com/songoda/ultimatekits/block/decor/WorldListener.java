package com.songoda.ultimatekits.block.decor;

import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.ChunkUnloadEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.event.world.WorldLoadEvent;
import org.bukkit.event.world.WorldUnloadEvent;

/**
 * Feeds the world's own comings and goings to {@link DecorLifecycle}. Design 6.3: these events
 * only ever create or remove decorations, never a storage write.
 */
public final class WorldListener implements Listener {

    private final DecorLifecycle decor;

    public WorldListener(DecorLifecycle decor) {
        this.decor = decor;
    }

    @EventHandler
    public void onChunkLoad(ChunkLoadEvent event) {
        decor.onChunkLoad(event.getChunk());
    }

    /**
     * A chunk's entities arrive separately from its blocks, so this is the first moment the
     * decoration can see what an earlier session left in the chunk.
     */
    @EventHandler
    public void onEntitiesLoad(EntitiesLoadEvent event) {
        decor.onEntitiesLoad(event.getChunk());
    }

    @EventHandler
    public void onChunkUnload(ChunkUnloadEvent event) {
        decor.onChunkUnload(event.getChunk());
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        decor.onWorldLoad(event.getWorld());
    }

    @EventHandler
    public void onWorldUnload(WorldUnloadEvent event) {
        decor.onWorldUnload(event.getWorld());
    }
}
