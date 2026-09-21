package com.songoda.ultimatekits.reward;

import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

/**
 * Takes the payment out of a player's hand once a reward is owed. Design 6.2's second half, and
 * the only place it is written: a key and a crate are spent by the same rule, and a fix that
 * landed in one of two copies would leave the other paying out for free.
 */
public final class HandSlot {

    private HandSlot() {
    }

    /**
     * Removes exactly one item from {@code hand}, but only while the slot still holds what the
     * give pipeline was asked about.
     *
     * @param player the player paying
     * @param hand the slot the payment was read from
     * @param expected the item as it was before the give pipeline ran
     * @return true when one item was taken, false when the slot no longer holds that item and
     *         nothing was taken in its place
     */
    public static boolean consumeOne(Player player, EquipmentSlot hand, ItemStack expected) {
        PlayerInventory inventory = player.getInventory();
        ItemStack current = inventory.getItem(hand);
        if (current == null || !current.isSimilar(expected)) {
            return false;
        }
        if (current.getAmount() <= 1) {
            inventory.setItem(hand, null);
            return true;
        }
        current.setAmount(current.getAmount() - 1);
        inventory.setItem(hand, current);
        return true;
    }
}
