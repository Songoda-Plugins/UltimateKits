package com.songoda.ultimatekits.startup;

import com.songoda.ultimatekits.api.block.KitBlockManager;
import com.songoda.ultimatekits.api.kit.Kit;
import com.songoda.ultimatekits.api.kit.KitItem;
import com.songoda.ultimatekits.category.CategoryManager;
import com.songoda.ultimatekits.config.GeneralSettingsView;
import com.songoda.ultimatekits.kit.KitDefinition;
import com.songoda.ultimatekits.kit.KitDirectory;
import com.songoda.ultimatekits.kit.KitManagerImpl;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DefaultKitsTest {

    private KitDirectory directory;
    private List<KitDefinition> stored;

    @BeforeEach
    void setUp() {
        MockBukkit.mock();
        stored = new ArrayList<>();
        directory = mock(KitDirectory.class);
        when(directory.load()).thenReturn(stored);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void createsToolsAndBetterToolsWithTheirDelays() {
        KitManagerImpl manager = manager();

        new DefaultKits(manager, true).run();

        assertThat(manager.getKits()).extracting(Kit::key).containsExactly("tools", "better_tools");
        assertThat(delayOf(manager, "tools")).isEqualTo(10);
        assertThat(delayOf(manager, "better_tools")).isEqualTo(300);
    }

    @Test
    void toolsHoldsPlainStoneToolsAndBetterToolsEnchantedDiamondOnes() {
        KitManagerImpl manager = manager();

        new DefaultKits(manager, true).run();

        assertThat(itemsOf(manager, "tools")).extracting(item -> item.item().getType())
                .containsExactly(Material.STONE_SWORD, Material.STONE_PICKAXE, Material.STONE_AXE,
                        Material.STONE_SHOVEL, Material.STONE_HOE);
        assertThat(itemsOf(manager, "tools")).allMatch(item -> item.item().getEnchantments().isEmpty());
        assertThat(itemsOf(manager, "better_tools")).extracting(item -> item.item().getType())
                .containsExactly(Material.DIAMOND_SWORD, Material.DIAMOND_PICKAXE, Material.DIAMOND_AXE,
                        Material.DIAMOND_SHOVEL, Material.DIAMOND_HOE);
        assertThat(itemsOf(manager, "better_tools"))
                .allMatch(item -> item.item().getEnchantmentLevel(Enchantment.UNBREAKING) == 3);
    }

    @Test
    void eachKitHasAnIconMatchingItsTier() {
        KitManagerImpl manager = manager();

        new DefaultKits(manager, true).run();

        assertThat(iconOf(manager, "tools")).isEqualTo(Material.STONE_PICKAXE);
        assertThat(iconOf(manager, "better_tools")).isEqualTo(Material.DIAMOND_PICKAXE);
    }

    private static Material iconOf(KitManagerImpl manager, String key) {
        return manager.getKit(key).orElseThrow().displayItem().orElseThrow().getType();
    }

    private static long delayOf(KitManagerImpl manager, String key) {
        return manager.getKit(key).orElseThrow().delaySeconds();
    }

    private static List<KitItem.ItemReward> itemsOf(KitManagerImpl manager, String key) {
        return manager.getKit(key).orElseThrow().items().stream()
                .map(KitItem.ItemReward.class::cast)
                .toList();
    }

    private KitManagerImpl manager() {
        CategoryManager categories = mock(CategoryManager.class);
        when(categories.get(anyString())).thenReturn(Optional.empty());
        KitBlockManager blocks = mock(KitBlockManager.class);
        when(blocks.getBlocks(anyString())).thenReturn(List.of());
        return new KitManagerImpl(directory, categories, blocks, mock(GeneralSettingsView.class));
    }
}
