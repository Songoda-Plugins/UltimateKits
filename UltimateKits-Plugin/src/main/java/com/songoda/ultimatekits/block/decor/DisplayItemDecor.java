package com.songoda.ultimatekits.block.decor;

import com.songoda.core.compatibility.KnownServerVersions;
import com.songoda.core.compatibility.ServerVersion;
import com.songoda.core.compatibility.folia.SchedulerTask;
import com.songoda.core.compatibility.folia.SchedulerUtils;
import com.songoda.ultimatekits.Regions;
import com.songoda.ultimatekits.api.block.BlockPosition;
import com.songoda.ultimatekits.api.block.KitBlock;
import com.songoda.ultimatekits.api.kit.Kit;
import com.songoda.ultimatekits.api.kit.KitItem;
import com.songoda.ultimatekits.api.kit.KitManager;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.inventory.ItemStack;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * The item floating above a kit block, cycling through what the kit gives.
 *
 * <p>Design 6.4: every entity carries this plugin's key with the id of the session that spawned
 * it. A crash leaves its entities behind, so the first time a block in a chunk is decorated the
 * chunk is swept for items tagged by an earlier session and they are removed before anything new
 * is spawned. An entity of the running session is adopted rather than duplicated, which is what
 * makes a second {@code show} a no-op.
 */
public final class DisplayItemDecor implements Decor {

    private static final int CYCLE_TICKS = 30;
    private static final int NEIGHBOUR_CHUNKS = 1;
    private static final double HOVER_HEIGHT = 1.2;
    private static final List<String> IGNORE_METADATA = List.of("US_EXEMPT", "displayItem", "betterdrops_ignore");

    private final Plugin plugin;
    private final KitManager kits;
    private final DisplayItemTag tag;
    private final Map<BlockPosition, UUID> spawned = new ConcurrentHashMap<>();
    private final Map<BlockPosition, Integer> cycle = new ConcurrentHashMap<>();

    private @Nullable SchedulerTask task;

    public DisplayItemDecor(Plugin plugin, KitManager kits, DisplayItemTag tag) {
        this.plugin = plugin;
        this.kits = kits;
        this.tag = tag;
    }

    @Override
    public boolean enabledFor(KitBlock block) {
        return block.decor().displayItems();
    }

    @Override
    public void show(KitBlock block, Location location) {
        Location hover = hover(location);
        Item adopted = sweep(hover, block.position());
        Item item = adopted != null ? adopted : spawn(hover, block.position(), itemFor(block, 0));
        spawned.put(block.position(), item.getUniqueId());
        refresh(block);
    }

    @Override
    public void hide(KitBlock block) {
        UUID id = spawned.remove(block.position());
        cycle.remove(block.position());
        remove(id);
    }

    /**
     * Also puts the entity back where it belongs: gravity is off, but a current still carries an
     * item away, and a kit block's item that floats off down a river is worse than no item.
     */
    @Override
    public void refresh(KitBlock block) {
        Item item = entity(spawned.get(block.position()));
        if (item == null) {
            return;
        }
        block.position().toLocation().map(DisplayItemDecor::hover)
                .filter(hover -> !hover.equals(item.getLocation()))
                .ifPresent(hover -> moveBack(item, hover));
        item.setVelocity(new Vector(0, 0, 0));
        ItemStack next = itemFor(block, cycle.getOrDefault(block.position(), 0));
        if (!next.equals(item.getItemStack())) {
            item.setItemStack(next);
        }
        item.setTicksLived(1);
    }

    /**
     * At shutdown on Folia an item outside this thread's region cannot be reached any more; it is
     * left for the next start, which clears every display item of an earlier session.
     */
    @Override
    public void hideAll() {
        spawned.forEach((position, id) -> position.toLocation()
                .ifPresent(location -> Regions.run(plugin, location, () -> remove(id))));
        spawned.clear();
        cycle.clear();
    }

    @Override
    public void start(Supplier<Collection<KitBlock>> active) {
        task = SchedulerUtils.runTaskTimer(plugin, () -> tick(active.get()), CYCLE_TICKS, CYCLE_TICKS);
    }

    @Override
    public void stop() {
        if (task != null) {
            SchedulerUtils.cancelTask(task);
            task = null;
        }
    }

    /**
     * Shows the next item of every decorated block, and puts back any entity that is no longer
     * there. Something else may have removed it - another plugin, an admin, or a chunk that was
     * still loading its entities when the block was first decorated - and a kit block without its
     * floating item would otherwise stay bare until the chunk is reloaded.
     */
    public void tick(Collection<KitBlock> active) {
        for (KitBlock block : active) {
            if (enabledFor(block)) {
                block.position().toLocation()
                        .ifPresent(location -> Regions.run(plugin, location, () -> tick(block, location)));
            }
        }
    }

    private void tick(KitBlock block, Location location) {
        cycle.merge(block.position(), 1, Integer::sum);
        if (entity(spawned.get(block.position())) == null) {
            show(block, location);
        } else {
            refresh(block);
        }
    }

    /**
     * Walks the chunk the item belongs in and its neighbours, because a current can carry the
     * entity across a chunk border and it is still this block's item. Everything an earlier
     * session left goes, this block's second item goes, and the first one is adopted - so a block
     * ends up with exactly one however it got there.
     */
    private @Nullable Item sweep(Location hover, BlockPosition position) {
        Item mine = null;
        for (Chunk chunk : neighbourhood(hover)) {
            for (Entity entity : chunk.getEntities()) {
                if (!(entity instanceof Item item) || !tag.isDisplayItem(item)) {
                    continue;
                }
                if (tag.isFromAnEarlierSession(item)) {
                    item.remove();
                } else if (tag.belongsTo(item, position)) {
                    if (mine == null) {
                        mine = item;
                    } else {
                        item.remove();
                    }
                }
            }
        }
        return mine;
    }

    /**
     * Only the chunks that are already loaded: asking for one that is not would load it, and a
     * decoration must never pull a chunk into memory.
     */
    private static List<Chunk> neighbourhood(Location hover) {
        World world = hover.getWorld();
        int centreX = hover.getBlockX() >> 4;
        int centreZ = hover.getBlockZ() >> 4;
        List<Chunk> chunks = new ArrayList<>();
        chunks.add(hover.getChunk());
        for (int x = -NEIGHBOUR_CHUNKS; x <= NEIGHBOUR_CHUNKS; x++) {
            for (int z = -NEIGHBOUR_CHUNKS; z <= NEIGHBOUR_CHUNKS; z++) {
                boolean centre = x == 0 && z == 0;
                if (!centre && world.isChunkLoaded(centreX + x, centreZ + z)) {
                    chunks.add(world.getChunkAt(centreX + x, centreZ + z));
                }
            }
        }
        return chunks;
    }

    @SuppressWarnings("deprecation")
    private Item spawn(Location hover, BlockPosition position, ItemStack contents) {
        org.bukkit.util.Consumer<Item> prepare = item -> {
            item.setGravity(false);
            item.setVelocity(new Vector(0, 0, 0));
            item.setPickupDelay(Integer.MAX_VALUE);
            tag.tag(item, position);
            IGNORE_METADATA.forEach(name -> item.setMetadata(name, new FixedMetadataValue(plugin, true)));
        };
        if (ServerVersion.isAtLeastVersion(KnownServerVersions.V1_20_2)) {
            return hover.getWorld().dropItem(hover, contents, prepare);
        }
        return dropItemBefore1_20_2(hover, contents, prepare);
    }

    /**
     * Until 1.20.2 the overload took Bukkit's own {@code Consumer}; the stacker metadata has to be
     * on the item before {@code ItemSpawnEvent} fires, so dropping first and configuring after is
     * not equivalent.
     */
    @SuppressWarnings("deprecation")
    private static Item dropItemBefore1_20_2(Location hover, ItemStack contents,
                                             org.bukkit.util.Consumer<Item> prepare) {
        try {
            return (Item) World.class
                    .getMethod("dropItem", Location.class, ItemStack.class, org.bukkit.util.Consumer.class)
                    .invoke(hover.getWorld(), hover, contents, prepare);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("World#dropItem with a Bukkit Consumer is missing", e);
        }
    }

    /**
     * Folia only allows the asynchronous teleport, which MockBukkit does not implement.
     */
    private static void moveBack(Item item, Location hover) {
        if (SchedulerUtils.isFolia()) {
            item.teleportAsync(hover);
        } else {
            item.teleport(hover);
        }
    }

    private void remove(@Nullable UUID id) {
        Item item = entity(id);
        if (item != null) {
            item.remove();
        }
    }

    private @Nullable Item entity(@Nullable UUID id) {
        if (id == null) {
            return null;
        }
        Entity entity = plugin.getServer().getEntity(id);
        return entity instanceof Item item && item.isValid() ? item : null;
    }

    /**
     * With the override on, the block shows the kit's own display item and nothing else.
     */
    private ItemStack itemFor(KitBlock block, int step) {
        List<ItemStack> choices = choices(block);
        return choices.get(Math.floorMod(step, choices.size())).clone();
    }

    private List<ItemStack> choices(KitBlock block) {
        Kit kit = kits.getKit(block.kitKey()).orElse(null);
        if (kit == null) {
            return List.of(new ItemStack(Material.CHEST));
        }
        if (block.decor().displayItemOverride()) {
            return List.of(kit.displayItem().orElseGet(() -> new ItemStack(Material.CHEST)));
        }
        List<ItemStack> items = new ArrayList<>();
        for (KitItem reward : kit.items()) {
            reward.options().displayItem().or(() -> asItem(reward)).ifPresent(items::add);
        }
        if (items.isEmpty()) {
            items.add(kit.displayItem().orElseGet(() -> new ItemStack(Material.CHEST)));
        }
        return items;
    }

    private static Optional<ItemStack> asItem(KitItem reward) {
        return reward instanceof KitItem.ItemReward item ? Optional.of(item.item()) : Optional.empty();
    }

    private static Location hover(Location location) {
        return location.clone().add(0.5, HOVER_HEIGHT, 0.5);
    }
}
