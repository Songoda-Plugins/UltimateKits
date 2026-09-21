package com.songoda.ultimatekits.gui.admin;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Where a shift-clicked stack lands. The server would drop it into the first free slot of the whole
 * menu, which is the function bar.
 */
class EditorGridTest {

    private Inventory grid;

    @BeforeEach
    void setUp() {
        MockBukkit.mock();
        grid = Bukkit.createInventory(null, EditorLayout.SIZE);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void aStackGoesIntoTheFirstFreeItemSlotAndNowhereElse() {
        int moved = EditorGrid.add(grid, new ItemStack(Material.DIAMOND, 5));

        assertThat(moved).isEqualTo(5);
        assertThat(grid.getItem(10)).isEqualTo(new ItemStack(Material.DIAMOND, 5));
        assertThat(nonItemSlotsAreEmpty()).isTrue();
    }

    @Test
    void aStackMergesIntoAMatchingOneBeforeTakingAFreeSlot() {
        grid.setItem(10, new ItemStack(Material.DIAMOND, 60));

        int moved = EditorGrid.add(grid, new ItemStack(Material.DIAMOND, 10));

        assertThat(moved).isEqualTo(10);
        assertThat(grid.getItem(10).getAmount()).isEqualTo(64);
        assertThat(grid.getItem(11)).isEqualTo(new ItemStack(Material.DIAMOND, 6));
    }

    @Test
    void aDifferentItemDoesNotMergeIntoAnExistingStack() {
        grid.setItem(10, new ItemStack(Material.DIAMOND, 1));

        EditorGrid.add(grid, new ItemStack(Material.EMERALD, 1));

        assertThat(grid.getItem(10)).isEqualTo(new ItemStack(Material.DIAMOND, 1));
        assertThat(grid.getItem(11)).isEqualTo(new ItemStack(Material.EMERALD, 1));
    }

    @Test
    void aFullItemAreaTakesNothingAndLeavesTheFunctionBarAlone() {
        for (int slot : EditorLayout.itemSlots()) {
            grid.setItem(slot, new ItemStack(Material.STONE, 64));
        }

        int moved = EditorGrid.add(grid, new ItemStack(Material.DIAMOND, 3));

        assertThat(moved).isZero();
        assertThat(nonItemSlotsAreEmpty()).isTrue();
    }

    /**
     * The last item slot has room for four more diamonds and there is no empty slot behind it, so
     * only four of the sixty-four go in and the rest stays with the admin.
     */
    @Test
    void aStackBiggerThanTheRemainingRoomOnlyReportsWhatFitted() {
        int[] slots = EditorLayout.itemSlots();
        for (int slot : Arrays.copyOf(slots, slots.length - 1)) {
            grid.setItem(slot, new ItemStack(Material.STONE, 64));
        }
        grid.setItem(slots[slots.length - 1], new ItemStack(Material.DIAMOND, 60));

        int moved = EditorGrid.add(grid, new ItemStack(Material.DIAMOND, 64));

        assertThat(moved).isEqualTo(4);
        assertThat(grid.getItem(43)).isEqualTo(new ItemStack(Material.DIAMOND, 64));
        assertThat(nonItemSlotsAreEmpty()).isTrue();
    }

    private boolean nonItemSlotsAreEmpty() {
        for (int slot = 0; slot < EditorLayout.SIZE; slot++) {
            if (!EditorLayout.isItemSlot(slot) && grid.getItem(slot) != null) {
                return false;
            }
        }
        return true;
    }
}
