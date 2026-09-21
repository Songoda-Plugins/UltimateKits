package com.songoda.ultimatekits.key;

import com.songoda.core.vortexcore.text.lang.Lang;
import com.songoda.ultimatekits.config.GeneralSettingsView;
import com.songoda.ultimatekits.gui.FakeTexts;
import com.songoda.ultimatekits.gui.LegacyItemText;
import com.songoda.ultimatekits.kit.KitDefinition;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.event.block.BlockPlaceEvent;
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

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

class KeyPlaceListenerTest {

    private final GeneralSettingsView settings = mock(GeneralSettingsView.class);

    private ServerMock server;
    private WorldMock world;
    private PlayerMock player;
    private KeyItems keys;
    private MockedStatic<Lang> lang;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        world = server.addSimpleWorld("world");
        Plugin plugin = MockBukkit.createMockPlugin();
        lang = mockStatic(Lang.class);
        player = server.addPlayer();
        when(settings.keyMaterial()).thenReturn(Material.TRIPWIRE_HOOK);
        keys = new KeyItems(plugin, settings, new FakeTexts(), new LegacyItemText());
        server.getPluginManager().registerEvents(new KeyPlaceListener(keys), plugin);
    }

    @AfterEach
    void tearDown() {
        lang.close();
        MockBukkit.unmock();
    }

    @Test
    void aKeyCannotBePlacedAsABlock() {
        BlockPlaceEvent event = placeEvent(key());

        server.getPluginManager().callEvent(event);

        assertThat(event.isCancelled()).isTrue();
        lang.verify(() -> Lang.send(player, "General.Key Not Placeable"));
    }

    @Test
    void anOrdinaryItemOfTheSameMaterialIsStillPlaceable() {
        BlockPlaceEvent event = placeEvent(new ItemStack(Material.TRIPWIRE_HOOK));

        server.getPluginManager().callEvent(event);

        assertThat(event.isCancelled()).isFalse();
        lang.verifyNoInteractions();
    }

    private ItemStack key() {
        return keys.create(Optional.of(new KitDefinition("tools")),
                KeyDefinitionEntry.of("Regular", 3, 1, false), 1);
    }

    private BlockPlaceEvent placeEvent(ItemStack inHand) {
        Block placed = world.getBlockAt(0, 65, 0);
        Block against = world.getBlockAt(0, 64, 0);
        return new BlockPlaceEvent(placed, placed.getState(), against, inHand, player, true, EquipmentSlot.HAND);
    }
}
