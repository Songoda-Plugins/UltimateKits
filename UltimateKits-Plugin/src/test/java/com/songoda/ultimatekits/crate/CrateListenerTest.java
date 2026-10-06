package com.songoda.ultimatekits.crate;

import com.songoda.core.vortexcore.text.MiniMessagePlaceholder;
import com.songoda.core.vortexcore.text.lang.Lang;
import com.songoda.ultimatekits.api.block.KitBlockManager;
import com.songoda.ultimatekits.api.give.GiveResult;
import com.songoda.ultimatekits.api.give.GiveSource;
import com.songoda.ultimatekits.api.kit.Kit;
import com.songoda.ultimatekits.api.kit.KitManager;
import com.songoda.ultimatekits.gui.FakeTexts;
import com.songoda.ultimatekits.gui.LegacyItemText;
import com.songoda.ultimatekits.gui.Menus;
import com.songoda.ultimatekits.kit.KitDefinition;
import com.songoda.ultimatekits.reward.GiveMessages;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.event.Event;
import org.bukkit.event.block.Action;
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
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class CrateListenerTest {

    private static final GiveResult GIVEN = new GiveResult.Given(List.of());

    private final CrateOpenService crates = mock(CrateOpenService.class);
    private final KitManager kits = mock(KitManager.class);
    private final GiveMessages giveMessages = mock(GiveMessages.class);
    private final Menus menus = mock(Menus.class);
    private final KitDefinition tools = new KitDefinition("tools");

    private ServerMock server;
    private WorldMock world;
    private PlayerMock player;
    private CrateItems crateItems;
    private MockedStatic<Lang> lang;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        world = server.addSimpleWorld("world");
        Plugin plugin = MockBukkit.createMockPlugin();
        lang = mockStatic(Lang.class);
        player = server.addPlayer();
        crateItems = new CrateItems(plugin, new FakeTexts(), new LegacyItemText());
        when(kits.getKit(anyString())).thenReturn(Optional.empty());
        when(kits.getKit("tools")).thenReturn(Optional.of(tools));
        server.getPluginManager().registerEvents(
                new CrateListener(crateItems, crates, kits, mock(KitBlockManager.class), giveMessages, menus), plugin);
    }

    @AfterEach
    void tearDown() {
        lang.close();
        MockBukkit.unmock();
    }

    @Test
    void aRightClickInTheAirOpensTheCrate() {
        hold(crate("tools"));
        when(crates.open(player, EquipmentSlot.HAND))
                .thenReturn(new CrateOpenService.Result(CrateOpenService.Outcome.OPENED,
                        Optional.of(tools), Optional.of(GIVEN)));
        PlayerInteractEvent event = interact(Action.RIGHT_CLICK_AIR, null);

        server.getPluginManager().callEvent(event);

        verify(crates).open(player, EquipmentSlot.HAND);
        verify(giveMessages).send(player, tools, GiveSource.CRATE, GIVEN);
        assertThat(event.useItemInHand()).isEqualTo(Event.Result.DENY);
    }

    /**
     * A crate is a chest; if the event were not cancelled the right click would place it.
     */
    @Test
    void aRightClickOnABlockOpensTheCrateAndDoesNotPlaceIt() {
        hold(crate("tools"));
        when(crates.open(player, EquipmentSlot.HAND))
                .thenReturn(new CrateOpenService.Result(CrateOpenService.Outcome.OPENED,
                        Optional.of(tools), Optional.of(GIVEN)));
        PlayerInteractEvent event = interact(Action.RIGHT_CLICK_BLOCK, world.getBlockAt(0, 64, 0));

        server.getPluginManager().callEvent(event);

        verify(crates).open(player, EquipmentSlot.HAND);
        assertThat(event.isCancelled()).isTrue();
    }

    @Test
    void aLeftClickPreviewsTheKitWithoutOpeningTheCrate() {
        hold(crate("tools"));
        PlayerInteractEvent event = interact(Action.LEFT_CLICK_AIR, null);

        server.getPluginManager().callEvent(event);

        verify(menus).openPreview(player, tools);
        verifyNoInteractions(crates);
        assertThat(event.useItemInHand()).isEqualTo(Event.Result.DENY);
    }

    /**
     * The handler deliberately does not ignore cancellation: Bukkit reports a click into the air
     * as cancelled from birth, and a crate changes nothing in the world, so a region that denies
     * interaction still lets a player open one.
     */
    @Test
    void aCancelledClickStillOpensTheCrate() {
        hold(crate("tools"));
        when(crates.open(player, EquipmentSlot.HAND))
                .thenReturn(new CrateOpenService.Result(CrateOpenService.Outcome.OPENED,
                        Optional.of(tools), Optional.of(GIVEN)));
        PlayerInteractEvent event = interact(Action.RIGHT_CLICK_BLOCK, world.getBlockAt(0, 64, 0));
        event.setCancelled(true);

        server.getPluginManager().callEvent(event);

        verify(crates).open(player, EquipmentSlot.HAND);
    }

    @Test
    void anOrdinaryChestIsLeftAlone() {
        hold(new ItemStack(Material.CHEST));
        PlayerInteractEvent event = interact(Action.RIGHT_CLICK_BLOCK, world.getBlockAt(0, 64, 0));

        server.getPluginManager().callEvent(event);

        verifyNoInteractions(crates, menus);
        assertThat(event.isCancelled()).isFalse();
    }

    @Test
    void aCrateForAKitThatIsGoneSaysSoRatherThanOpeningNothing() {
        hold(crate("deleted"));
        when(crates.open(player, EquipmentSlot.HAND))
                .thenReturn(new CrateOpenService.Result(CrateOpenService.Outcome.UNKNOWN_KIT,
                        Optional.empty(), Optional.empty()));
        PlayerInteractEvent event = interact(Action.RIGHT_CLICK_AIR, null);

        server.getPluginManager().callEvent(event);

        lang.verify(() -> Lang.send(eq(player), eq("Commands.Unknown Kit"), any(MiniMessagePlaceholder.class)));
        verifyNoInteractions(giveMessages);
        assertThat(event.useItemInHand()).isEqualTo(Event.Result.DENY);
    }

    @Test
    void aCrateWhoseTypeIsGoneSaysSo() {
        hold(crate("tools"));
        when(crates.open(player, EquipmentSlot.HAND))
                .thenReturn(new CrateOpenService.Result(CrateOpenService.Outcome.UNKNOWN_TYPE,
                        Optional.empty(), Optional.empty()));

        server.getPluginManager().callEvent(interact(Action.RIGHT_CLICK_AIR, null));

        lang.verify(() -> Lang.send(player, "General.Unusable Crate"));
    }

    @Test
    void aLeftClickWithACrateForAKitThatIsGoneOpensNoMenu() {
        hold(crate("deleted"));

        server.getPluginManager().callEvent(interact(Action.LEFT_CLICK_AIR, null));

        verifyNoInteractions(menus);
        lang.verify(() -> Lang.send(eq(player), eq("Commands.Unknown Kit"), any(MiniMessagePlaceholder.class)));
    }

    private void hold(ItemStack item) {
        player.getInventory().setItem(EquipmentSlot.HAND, item);
    }

    private ItemStack crate(String kitKey) {
        Kit kit = kitKey.equals("tools") ? tools : new KitDefinition(kitKey);
        return crateItems.create(kit, CrateDefinitionEntry.of("Regular", 3, 1), 1);
    }

    private PlayerInteractEvent interact(Action action, Block clicked) {
        return new PlayerInteractEvent(player, action, player.getInventory().getItemInMainHand(),
                clicked, BlockFace.UP, EquipmentSlot.HAND);
    }
}
