package com.songoda.ultimatekits.reward;

import com.songoda.ultimatekits.api.kit.KitItem;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.List;

public final class InventorySpace {

    private static final int STORAGE_SLOTS = 36;

    private InventorySpace() {
    }

    public static int freeSlots(PlayerInventory inventory) {
        int free = 0;
        for (int slot = 0; slot < STORAGE_SLOTS; slot++) {
            if (isEmpty(inventory.getItem(slot))) {
                free++;
            }
        }
        return free;
    }

    public static int slotsNeeded(List<KitItem> rewards) {
        return rewards.stream()
                .filter(KitItem.ItemReward.class::isInstance)
                .mapToInt(reward -> stacksFor(((KitItem.ItemReward) reward).item()))
                .sum();
    }

    public static boolean fits(PlayerInventory inventory, List<KitItem> rewards) {
        return freeSlots(inventory) >= slotsNeeded(rewards);
    }

    private static boolean isEmpty(ItemStack item) {
        return item == null || item.getType() == Material.AIR;
    }

    private static int stacksFor(ItemStack item) {
        int maxStackSize = Math.max(1, item.getMaxStackSize());
        return (item.getAmount() + maxStackSize - 1) / maxStackSize;
    }
}
