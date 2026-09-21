package com.songoda.ultimatekits.gui.admin;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Puts items into the editor's item area.
 *
 * <p>A shift-click is handled here rather than left to the server: the server would drop the stack
 * into the first free slot of the whole menu, which includes the function bar and the panes around
 * the item area.
 */
final class EditorGrid {

    private EditorGrid() {
    }

    /**
     * Fills as many item slots as the stack needs and returns how many of it went in.
     */
    static int add(Inventory top, ItemStack stack) {
        int remaining = merge(top, stack, stack.getAmount());
        remaining = fillEmpty(top, stack, remaining);
        return stack.getAmount() - remaining;
    }

    private static int merge(Inventory top, ItemStack stack, int remaining) {
        for (int slot : EditorLayout.itemSlots()) {
            ItemStack present = top.getItem(slot);
            if (remaining <= 0 || present == null || !present.isSimilar(stack)) {
                continue;
            }
            int room = maxStack(top, stack) - present.getAmount();
            if (room <= 0) {
                continue;
            }
            int moved = Math.min(room, remaining);
            present.setAmount(present.getAmount() + moved);
            top.setItem(slot, present);
            remaining -= moved;
        }
        return remaining;
    }

    private static int fillEmpty(Inventory top, ItemStack stack, int remaining) {
        for (int slot : EditorLayout.itemSlots()) {
            if (remaining <= 0 || isReal(top.getItem(slot))) {
                continue;
            }
            int moved = Math.min(maxStack(top, stack), remaining);
            ItemStack placed = stack.clone();
            placed.setAmount(moved);
            top.setItem(slot, placed);
            remaining -= moved;
        }
        return remaining;
    }

    private static int maxStack(Inventory top, ItemStack stack) {
        return Math.min(stack.getMaxStackSize(), top.getMaxStackSize());
    }

    private static boolean isReal(@Nullable ItemStack stack) {
        return stack != null && !stack.getType().isAir();
    }
}
