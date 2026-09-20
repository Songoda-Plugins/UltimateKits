package com.songoda.ultimatekits.block;

import com.songoda.core.vortexcore.text.lang.Lang;
import com.songoda.ultimatekits.api.block.BlockPosition;
import com.songoda.ultimatekits.api.give.KitGiver;
import com.songoda.ultimatekits.api.kit.KitManager;
import com.songoda.ultimatekits.block.decor.DisplayItemTag;
import com.songoda.ultimatekits.gui.Menus;
import com.songoda.ultimatekits.persistence.WriteQueue;
import com.songoda.ultimatekits.reward.GiveMessages;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Item;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;
import org.mockito.MockedStatic;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class KitBlockListenerTest {

    private static final BlockPosition SPAWN = new BlockPosition("world", 10, 64, 20);

    private final KitBlockRepository repository = mock(KitBlockRepository.class);

    private ServerMock server;
    private WorldMock world;
    private Plugin plugin;
    private DisplayItemTag tag;
    private KitBlockManagerImpl blocks;
    private MockedStatic<Lang> lang;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        world = server.addSimpleWorld("world");
        plugin = MockBukkit.createMockPlugin();
        lang = mockStatic(Lang.class);
        when(repository.findAll()).thenReturn(List.of());
        when(repository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(repository.delete(any())).thenReturn(1);
        tag = new DisplayItemTag(plugin, "session-one");
        blocks = new KitBlockManagerImpl(repository, new WriteQueue(Runnable::run));
        server.getPluginManager().registerEvents(new KitBlockListener(blocks, mock(KitManager.class),
                mock(KitGiver.class), mock(GiveMessages.class), mock(Menus.class), tag), plugin);
    }

    @AfterEach
    void tearDown() {
        lang.close();
        MockBukkit.unmock();
    }

    @Test
    void breakingAKitBlockUnbindsIt() {
        blocks.bind(SPAWN, "tools");

        server.getPluginManager().callEvent(breakEvent(false));

        assertThat(blocks.getBlock(SPAWN)).isEmpty();
    }

    /**
     * A protection plugin cancels the break and the block stays standing, so the binding has to
     * stay with it.
     */
    @Test
    void aCancelledBreakLeavesTheBindingAndWritesNothing() {
        blocks.bind(SPAWN, "tools");
        clearInvocations(repository);

        server.getPluginManager().callEvent(breakEvent(true));

        assertThat(blocks.getBlock(SPAWN)).isPresent();
        verifyNoInteractions(repository);
    }

    @Test
    void breakingABlockThatIsNotBoundChangesNothing() {
        clearInvocations(repository);

        server.getPluginManager().callEvent(breakEvent(false));

        verifyNoInteractions(repository);
    }

    @Test
    void aDisplayItemCannotBePickedUp() {
        EntityPickupItemEvent event = pickupEvent(taggedItem());

        server.getPluginManager().callEvent(event);

        assertThat(event.isCancelled()).isTrue();
    }

    @Test
    void anOrdinaryDroppedItemCanStillBePickedUp() {
        EntityPickupItemEvent event = pickupEvent(
                world.dropItem(SPAWN.toLocation().orElseThrow(), new ItemStack(Material.STONE)));

        server.getPluginManager().callEvent(event);

        assertThat(event.isCancelled()).isFalse();
    }

    private Item taggedItem() {
        Item item = world.dropItem(SPAWN.toLocation().orElseThrow(), new ItemStack(Material.STONE));
        tag.tag(item, SPAWN);
        return item;
    }

    private EntityPickupItemEvent pickupEvent(Item item) {
        return new EntityPickupItemEvent(server.addPlayer(), item, 0);
    }

    private BlockBreakEvent breakEvent(boolean cancelled) {
        PlayerMock breaker = server.addPlayer();
        Block block = world.getBlockAt(SPAWN.x(), SPAWN.y(), SPAWN.z());
        block.setType(Material.CHEST);
        BlockBreakEvent event = new BlockBreakEvent(block, breaker);
        event.setCancelled(cancelled);
        return event;
    }
}
