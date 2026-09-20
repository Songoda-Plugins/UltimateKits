package com.songoda.ultimatekits.block.decor;

import com.songoda.ultimatekits.api.block.BlockPosition;
import com.songoda.ultimatekits.api.kit.Kit;
import com.songoda.ultimatekits.api.kit.KitItem;
import com.songoda.ultimatekits.api.kit.KitManager;
import com.songoda.ultimatekits.api.kit.RewardOptions;
import com.songoda.ultimatekits.block.KitBlockEntity;
import com.songoda.ultimatekits.kit.KitDefinition;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DisplayItemDecorTest {

    private static final BlockPosition SPAWN = new BlockPosition("world", 10, 64, 20);
    private static final String SESSION = "session-two";

    private final KitManager kits = mock(KitManager.class);

    private ServerMock server;
    private WorldMock world;
    private Plugin plugin;
    private DisplayItemTag tag;
    private DisplayItemDecor decor;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        world = server.addSimpleWorld("world");
        plugin = MockBukkit.createMockPlugin();
        tag = new DisplayItemTag(plugin, SESSION);
        when(kits.getKit(anyString())).thenReturn(Optional.of(kit()));
        decor = new DisplayItemDecor(plugin, kits, tag);
        world.loadChunk(location().getChunk());
        world.loadChunk(nextChunk().getChunk());
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void showIsIdempotent() {
        decor.show(block(), location());
        decor.show(block(), location());

        assertThat(displayItems()).hasSize(1);
    }

    @Test
    void staleEntitiesFromPreviousSessionAreRemovedOnShow() {
        Item stale = stale(location().add(0.5, 1.2, 0.5));
        Item elsewhereInTheChunk = stale(location().add(3.5, 1.2, 2.5));

        decor.show(block(), location());

        assertThat(stale.isValid()).isFalse();
        assertThat(elsewhereInTheChunk.isValid()).isFalse();
        assertThat(displayItems()).hasSize(1);
    }

    @Test
    void hideRemovesEntity() {
        decor.show(block(), location());

        decor.hide(block());

        assertThat(displayItems()).isEmpty();
    }

    @Test
    void theDisplayItemIsTaggedWithThisSessionAndThisBlock() {
        decor.show(block(), location());

        Item item = displayItems().get(0);
        DisplayItemTag nextRun = new DisplayItemTag(plugin, "session-three");
        assertThat(nextRun.isFromAnEarlierSession(item)).isTrue();
        assertThat(tag.isFromAnEarlierSession(item)).isFalse();
        assertThat(tag.belongsTo(item, SPAWN)).isTrue();
        assertThat(tag.belongsTo(item, new BlockPosition("world", 11, 64, 20))).isFalse();
    }

    @Test
    void theDisplayItemIsInertAndIgnoredByStackingPlugins() {
        decor.show(block(), location());

        Item item = displayItems().get(0);
        assertThat(item.hasGravity()).isFalse();
        assertThat(item.getPickupDelay()).isGreaterThanOrEqualTo(Short.MAX_VALUE);
        assertThat(item.hasMetadata("US_EXEMPT")).isTrue();
        assertThat(item.hasMetadata("displayItem")).isTrue();
        assertThat(item.hasMetadata("betterdrops_ignore")).isTrue();
    }

    @Test
    void aTickPutsBackAnEntitySomethingElseRemoved() {
        decor.show(block(), location());
        displayItems().forEach(Item::remove);

        decor.tick(List.of(block()));

        assertThat(displayItems()).hasSize(1);
    }

    @Test
    void aTickShowsTheNextItemOfTheKit() {
        decor.show(block(), location());
        ItemStack first = displayItems().get(0).getItemStack();

        decor.tick(List.of(block()));

        assertThat(displayItems()).hasSize(1);
        assertThat(displayItems().get(0).getItemStack().getType()).isNotEqualTo(first.getType());
    }

    @Test
    void anItemThatDriftedIntoTheNextChunkIsStillTheSameBlocksItemAndIsBroughtBack() {
        decor.show(block(), location());
        Item drifted = displayItems().get(0);
        drifted.teleport(nextChunk());
        assertThat(nextChunk().getChunk()).isNotEqualTo(location().getChunk());

        decor.show(block(), location());

        assertThat(displayItems()).hasSize(1);
        decor.tick(List.of(block()));
        assertThat(displayItems().get(0).getLocation()).isEqualTo(location().add(0.5, 1.2, 0.5));
    }

    @Test
    void aSecondItemOfTheSameBlockIsSweptAwayWhereverItIs() {
        decor.show(block(), location());
        Item orphan = world.dropItem(nextChunk(), new ItemStack(Material.STONE));
        tag.tag(orphan, SPAWN);

        decor.show(block(), location());

        assertThat(displayItems()).hasSize(1);
    }

    @Test
    void hideAllRemovesEveryEntityItSpawned() {
        decor.show(block(), location());
        decor.show(KitBlockEntity.at(new BlockPosition("world", 11, 64, 20), "tools"),
                new Location(world, 11, 64, 20));

        decor.hideAll();

        assertThat(displayItems()).isEmpty();
    }

    private Item stale(Location at) {
        Item item = world.dropItem(at, new ItemStack(Material.STONE));
        new DisplayItemTag(plugin, "session-one").tag(item, SPAWN);
        return item;
    }

    private List<Item> displayItems() {
        return world.getEntities().stream()
                .filter(Item.class::isInstance)
                .map(Item.class::cast)
                .filter(tag::isDisplayItem)
                .filter(Entity::isValid)
                .toList();
    }

    private static KitBlockEntity block() {
        return KitBlockEntity.at(SPAWN, "tools");
    }

    private Location location() {
        return new Location(world, SPAWN.x(), SPAWN.y(), SPAWN.z());
    }

    private Location nextChunk() {
        return location().add(10.5, 1.2, 0.5);
    }

    private static Kit kit() {
        KitDefinition kit = new KitDefinition("tools");
        kit.setItems(Arrays.asList(
                new KitItem.ItemReward(new ItemStack(Material.DIAMOND_PICKAXE), RewardOptions.defaults()),
                new KitItem.ItemReward(new ItemStack(Material.DIAMOND_SHOVEL), RewardOptions.defaults())));
        return kit;
    }
}
