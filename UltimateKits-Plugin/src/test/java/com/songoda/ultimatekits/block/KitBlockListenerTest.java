package com.songoda.ultimatekits.block;

import com.songoda.core.vortexcore.text.lang.Lang;
import com.songoda.ultimatekits.Permissions;
import com.songoda.ultimatekits.api.block.BlockPosition;
import com.songoda.ultimatekits.api.block.KitBlockType;
import com.songoda.ultimatekits.api.give.GiveResult;
import com.songoda.ultimatekits.api.give.GiveSource;
import com.songoda.ultimatekits.block.decor.DisplayItemTag;
import com.songoda.ultimatekits.crate.CrateDefinitionEntry;
import com.songoda.ultimatekits.crate.CrateItems;
import com.songoda.ultimatekits.crate.CrateListener;
import com.songoda.ultimatekits.crate.CrateOpenService;
import com.songoda.ultimatekits.gui.FakeTexts;
import com.songoda.ultimatekits.gui.LegacyItemText;
import com.songoda.ultimatekits.gui.Menus;
import com.songoda.ultimatekits.key.KeyItems;
import com.songoda.ultimatekits.key.KeyRedeemService;
import com.songoda.ultimatekits.key.KeyTag;
import com.songoda.ultimatekits.kit.KitDefinition;
import com.songoda.ultimatekits.kit.KitManagerImpl;
import com.songoda.ultimatekits.persistence.WriteQueue;
import com.songoda.ultimatekits.reward.GiveMessages;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Item;
import org.bukkit.event.Event;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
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
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class KitBlockListenerTest {

    private static final BlockPosition SPAWN = new BlockPosition("world", 10, 64, 20);

    private final KitBlockRepository repository = mock(KitBlockRepository.class);
    private final KitManagerImpl kits = mock(KitManagerImpl.class);
    private final GiveMessages giveMessages = mock(GiveMessages.class);
    private final KeyItems keyItems = mock(KeyItems.class);
    private final KeyRedeemService keys = mock(KeyRedeemService.class);
    private final CrateOpenService crates = mock(CrateOpenService.class);
    private final Menus menus = mock(Menus.class);
    private final KitDefinition tools = new KitDefinition("tools");

    private CrateItems crateItems;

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
        when(kits.getKit(anyString())).thenReturn(Optional.empty());
        when(kits.getKit("tools")).thenReturn(Optional.of(tools));
        crateItems = new CrateItems(plugin, new FakeTexts(), new LegacyItemText());
        when(kits.displayNameOf(anyString())).thenReturn("Tools");
        server.getPluginManager().registerEvents(new KitBlockListener(blocks, kits,
                giveMessages, menus, tag, keyItems, keys, crateItems), plugin);
        server.getPluginManager().registerEvents(
                new CrateListener(crateItems, crates, kits, blocks, giveMessages, menus), plugin);
    }

    @AfterEach
    void tearDown() {
        lang.close();
        MockBukkit.unmock();
    }

    @Test
    void anAdminBreakingAKitBlockWhileSneakingUnbindsIt() {
        blocks.bind(SPAWN, "tools");
        BlockBreakEvent event = breakEvent(false, true, true);

        server.getPluginManager().callEvent(event);

        assertThat(event.isCancelled()).isFalse();
        assertThat(blocks.getBlock(SPAWN)).isEmpty();
    }

    /**
     * Left clicks are how a kit block is used, so a player spamming them to claim would otherwise
     * mine the block away on any server without a protection plugin.
     */
    @Test
    void aPlayerWithoutAdminCannotBreakAKitBlock() {
        blocks.bind(SPAWN, "tools");
        clearInvocations(repository);
        BlockBreakEvent event = breakEvent(false, false, true);

        server.getPluginManager().callEvent(event);

        assertThat(event.isCancelled()).isTrue();
        assertThat(blocks.getBlock(SPAWN)).isPresent();
        verifyNoInteractions(repository);
    }

    /**
     * An admin in creative breaks a block with the same left click that claims from it.
     */
    @Test
    void anAdminWhoIsNotSneakingIsToldHowToBreakAKitBlock() {
        blocks.bind(SPAWN, "tools");
        BlockBreakEvent event = breakEvent(false, true, false);

        server.getPluginManager().callEvent(event);

        assertThat(event.isCancelled()).isTrue();
        assertThat(blocks.getBlock(SPAWN)).isPresent();
        lang.verify(() -> Lang.send(event.getPlayer(), "General.Sneak To Break Kit Block"));
    }

    /**
     * A protection plugin cancels the break and the block stays standing, so the binding has to
     * stay with it.
     */
    @Test
    void aCancelledBreakLeavesTheBindingAndWritesNothing() {
        blocks.bind(SPAWN, "tools");
        clearInvocations(repository);

        server.getPluginManager().callEvent(breakEvent(true, true, true));

        assertThat(blocks.getBlock(SPAWN)).isPresent();
        verifyNoInteractions(repository);
    }

    @Test
    void breakingABlockThatIsNotBoundChangesNothing() {
        clearInvocations(repository);

        server.getPluginManager().callEvent(breakEvent(false, true, true));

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

    /**
     * Design 6.2: what the block decides is which branch runs; the service is the only thing that
     * touches the key, and it re-reads the hand slot for itself.
     */
    @Test
    void aKeyOnACrateBlockGoesToTheRedeemService() {
        PlayerMock player = crateBlockClicker();
        GiveResult given = new GiveResult.Given(List.of());
        when(keys.redeem(player, tools, EquipmentSlot.HAND))
                .thenReturn(new KeyRedeemService.Result(KeyRedeemService.Outcome.REDEEMED, Optional.of(given)));

        server.getPluginManager().callEvent(leftClick(player));

        verify(keys).redeem(player, tools, EquipmentSlot.HAND);
        verify(giveMessages).send(player, tools, GiveSource.KEY, given);
    }

    @Test
    void aKeyForAnotherKitIsToldApartFromNoKeyAtAll() {
        PlayerMock player = crateBlockClicker();
        when(keys.redeem(player, tools, EquipmentSlot.HAND))
                .thenReturn(new KeyRedeemService.Result(KeyRedeemService.Outcome.WRONG_KIT, Optional.empty()));

        server.getPluginManager().callEvent(leftClick(player));

        lang.verify(() -> Lang.send(player, "General.Wrong Key"));
    }

    @Test
    void anEmptyHandOnACrateBlockAsksForAKeyAndCallsNoService() {
        PlayerMock player = server.addPlayer();
        blocks.bind(SPAWN, "tools");
        blocks.setType(SPAWN, KitBlockType.CRATE);

        server.getPluginManager().callEvent(leftClick(player));

        verifyNoInteractions(keys);
        lang.verify(() -> Lang.send(player, "General.Need Key"));
    }

    /**
     * Task 6's rule, and it has been reverted once: a region that denies interaction should still
     * let a player use a kit block, because opening a menu changes nothing in the world. The
     * asymmetry with the break handler, which does ignore cancellation, is intended.
     */
    @Test
    void aCancelledClickStillOpensTheKitBlockMenu() {
        PlayerMock player = server.addPlayer();
        blocks.bind(SPAWN, "tools");
        PlayerInteractEvent event = rightClick(player);
        event.setCancelled(true);

        server.getPluginManager().callEvent(event);

        verify(menus).openPreview(player, tools);
    }

    @Test
    void aCancelledKeyClickOnACrateBlockStillRedeems() {
        PlayerMock player = crateBlockClicker();
        when(keys.redeem(player, tools, EquipmentSlot.HAND)).thenReturn(
                new KeyRedeemService.Result(KeyRedeemService.Outcome.REDEEMED,
                        Optional.of(new GiveResult.Given(List.of()))));
        PlayerInteractEvent event = leftClick(player);
        event.setCancelled(true);

        server.getPluginManager().callEvent(event);

        verify(keys).redeem(player, tools, EquipmentSlot.HAND);
    }

    /**
     * The item in the hand is what the player meant to use, so the crate wins and the block's own
     * menu stays shut; both listeners are registered here because the overlap is the point.
     */
    @Test
    void aCrateHeldOverAKitBlockOpensOnlyTheCrate() {
        PlayerMock player = server.addPlayer();
        blocks.bind(SPAWN, "tools");
        player.getInventory().setItem(EquipmentSlot.HAND, crate());
        when(crates.open(player, EquipmentSlot.HAND)).thenReturn(
                new CrateOpenService.Result(CrateOpenService.Outcome.OPENED, Optional.of(tools),
                        Optional.of(new GiveResult.Given(List.of()))));

        server.getPluginManager().callEvent(rightClick(player));

        verify(crates, times(1)).open(player, EquipmentSlot.HAND);
        verify(menus, never()).openPreview(any(), any());
    }

    /**
     * A vanilla client repeats a right click with the off hand when the main hand had nothing to
     * do with the block, which is the case for any kit block that is not a container. The main
     * hand already opened the block's menu by then.
     */
    @Test
    void aCrateInTheOffHandIsNotSpentByAClickOnAKitBlock() {
        PlayerMock player = server.addPlayer();
        blocks.bind(SPAWN, "tools");
        player.getInventory().setItem(EquipmentSlot.OFF_HAND, crate());
        PlayerInteractEvent offHand = click(player, Action.RIGHT_CLICK_BLOCK, EquipmentSlot.OFF_HAND);

        server.getPluginManager().callEvent(rightClick(player));
        server.getPluginManager().callEvent(offHand);

        verify(menus).openPreview(player, tools);
        verify(crates, never()).open(any(), any());
        assertThat(offHand.useItemInHand()).isEqualTo(Event.Result.DENY);
    }

    @Test
    void anOrdinaryItemOverAKitBlockStillOpensTheBlocksMenu() {
        PlayerMock player = server.addPlayer();
        blocks.bind(SPAWN, "tools");
        player.getInventory().setItem(EquipmentSlot.HAND, new ItemStack(Material.CHEST));

        server.getPluginManager().callEvent(rightClick(player));

        verify(menus).openPreview(player, tools);
        verifyNoInteractions(crates);
    }

    private ItemStack crate() {
        return crateItems.create(tools, CrateDefinitionEntry.of("Regular", 3, 1), 1);
    }

    private PlayerMock crateBlockClicker() {
        PlayerMock player = server.addPlayer();
        blocks.bind(SPAWN, "tools");
        blocks.setType(SPAWN, KitBlockType.CRATE);
        when(keyItems.read(any())).thenReturn(Optional.of(new KeyTag(Optional.of("tools"), "Regular")));
        return player;
    }

    private PlayerInteractEvent leftClick(PlayerMock player) {
        return click(player, Action.LEFT_CLICK_BLOCK);
    }

    private PlayerInteractEvent rightClick(PlayerMock player) {
        return click(player, Action.RIGHT_CLICK_BLOCK);
    }

    private PlayerInteractEvent click(PlayerMock player, Action action) {
        return click(player, action, EquipmentSlot.HAND);
    }

    private PlayerInteractEvent click(PlayerMock player, Action action, EquipmentSlot hand) {
        Block block = world.getBlockAt(SPAWN.x(), SPAWN.y(), SPAWN.z());
        block.setType(Material.CHEST);
        return new PlayerInteractEvent(player, action, player.getInventory().getItem(hand),
                block, BlockFace.UP, hand);
    }

    private Item taggedItem() {
        Item item = world.dropItem(SPAWN.toLocation().orElseThrow(), new ItemStack(Material.STONE));
        tag.tag(item, SPAWN);
        return item;
    }

    private EntityPickupItemEvent pickupEvent(Item item) {
        return new EntityPickupItemEvent(server.addPlayer(), item, 0);
    }

    private BlockBreakEvent breakEvent(boolean cancelled, boolean admin, boolean sneaking) {
        PlayerMock breaker = server.addPlayer();
        breaker.addAttachment(plugin, Permissions.ADMIN, admin);
        breaker.setSneaking(sneaking);
        Block block = world.getBlockAt(SPAWN.x(), SPAWN.y(), SPAWN.z());
        block.setType(Material.CHEST);
        BlockBreakEvent event = new BlockBreakEvent(block, breaker);
        event.setCancelled(cancelled);
        return event;
    }
}
