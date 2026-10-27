package com.songoda.ultimatekits.block.decor;

import com.songoda.core.hooks.internal.ReloadHook;
import com.songoda.core.vinject.annotation.RegisterReloadHook;
import com.songoda.ultimatekits.Regions;
import com.songoda.ultimatekits.api.block.BlockPosition;
import com.songoda.ultimatekits.api.block.KitBlock;
import com.songoda.ultimatekits.api.block.KitBlockManager;
import com.songoda.ultimatekits.block.KitBlockChangeListener;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.plugin.Plugin;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Decides which kit blocks are decorated right now and keeps the decorations in step with the
 * world. Design 6.3: a block whose world or chunk is not loaded is dormant - it is decorated by
 * nothing and, above all, never written back to storage because the world is missing. Nothing
 * here touches the repository.
 *
 * <p>Priority 0 is below the configuration's default of 10, and the core runs the higher priority
 * first, so the hologram layout has already been re-read when the decorations are redrawn.
 */
@RegisterReloadHook(priority = 0)
public final class DecorLifecycle implements KitBlockChangeListener, ReloadHook {

    private static final int CHUNK_SHIFT = 4;
    private static final Logger LOGGER = Logger.getLogger(DecorLifecycle.class.getName());

    private final Plugin plugin;
    private final KitBlockManager blocks;
    private final List<Decor> decors;
    private final Set<BlockPosition> active = ConcurrentHashMap.newKeySet();

    public DecorLifecycle(Plugin plugin, KitBlockManager blocks, List<Decor> decors) {
        this.plugin = plugin;
        this.blocks = blocks;
        this.decors = List.copyOf(decors);
    }

    public void start() {
        decors.forEach(decor -> decor.start(this::activeBlocks));
    }

    public void shutdown() {
        decors.forEach(Decor::stop);
        decors.forEach(Decor::hideAll);
        active.clear();
    }

    public Collection<KitBlock> activeBlocks() {
        return blocks.getBlocks().stream().filter(block -> active.contains(block.position())).toList();
    }

    public void onChunkLoad(Chunk chunk) {
        blocksIn(chunk).forEach(this::activateIfLoaded);
    }

    /**
     * A chunk's entities arrive after its blocks, so the decoration is shown again once they are
     * there: only then can it see what a dead session left behind and clear it away.
     */
    public void onEntitiesLoad(Chunk chunk) {
        blocksIn(chunk).forEach(this::activateIfLoaded);
    }

    public void onChunkUnload(Chunk chunk) {
        blocksIn(chunk).forEach(this::deactivate);
    }

    public void onWorldLoad(World world) {
        blocksIn(world.getName()).forEach(this::activateIfLoaded);
    }

    public void onWorldUnload(World world) {
        blocksIn(world.getName()).forEach(this::deactivate);
    }

    @Override
    public void onBound(KitBlock block) {
        activateIfLoaded(block);
    }

    @Override
    public void onChanged(KitBlock block) {
        activateIfLoaded(block);
    }

    @Override
    public void onUnbound(KitBlock block) {
        deactivate(block);
    }

    /**
     * A kit's price or title changed, so the blocks bound to it say something new.
     */
    public void onKitChanged(String kitKey) {
        blocks.getBlocks(kitKey).stream()
                .filter(block -> active.contains(block.position()))
                .forEach(block -> atBlock(block, () -> each(decor -> decor.refresh(block))));
    }

    @Override
    public void onReload() {
        activeBlocks().forEach(this::activateIfLoaded);
    }

    private void activateIfLoaded(KitBlock block) {
        Optional<Location> location = block.position().toLocation();
        if (location.isEmpty() || !isChunkLoaded(block.position())) {
            return;
        }
        active.add(block.position());
        show(block, location.get());
    }

    private void show(KitBlock block, Location location) {
        Regions.run(plugin, location, () -> each(decor -> {
            if (decor.enabledFor(block)) {
                decor.show(block, location);
            } else {
                decor.hide(block);
            }
        }));
    }

    private void deactivate(KitBlock block) {
        active.remove(block.position());
        atBlock(block, () -> each(decor -> decor.hide(block)));
    }

    /**
     * A block whose world is gone has nothing left in it to touch, so its bookkeeping is cleared
     * right here.
     */
    private void atBlock(KitBlock block, Runnable action) {
        block.position().toLocation().ifPresentOrElse(location -> Regions.run(plugin, location, action), action);
    }

    private void each(Consumer<Decor> action) {
        for (Decor decor : decors) {
            try {
                action.accept(decor);
            } catch (RuntimeException e) {
                LOGGER.log(Level.WARNING, e, () -> "A kit block decoration failed");
            }
        }
    }

    private Collection<KitBlock> blocksIn(Chunk chunk) {
        return blocks.getBlocks().stream()
                .filter(block -> block.position().worldName().equals(chunk.getWorld().getName()))
                .filter(block -> block.position().x() >> CHUNK_SHIFT == chunk.getX())
                .filter(block -> block.position().z() >> CHUNK_SHIFT == chunk.getZ())
                .toList();
    }

    private Collection<KitBlock> blocksIn(String worldName) {
        return blocks.getBlocks().stream()
                .filter(block -> block.position().worldName().equals(worldName))
                .toList();
    }

    private static boolean isChunkLoaded(BlockPosition position) {
        World world = Bukkit.getWorld(position.worldName());
        return world != null
                && world.isChunkLoaded(position.x() >> CHUNK_SHIFT, position.z() >> CHUNK_SHIFT);
    }
}
