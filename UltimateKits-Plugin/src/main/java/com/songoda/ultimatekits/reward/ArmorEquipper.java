package com.songoda.ultimatekits.reward;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

public final class ArmorEquipper {

    public boolean tryEquip(Player player, ItemStack item) {
        EquipmentSlot slot = slotFor(item.getType());
        if (slot == null) {
            return false;
        }
        PlayerInventory inventory = player.getInventory();
        ItemStack occupant = inventory.getItem(slot);
        if (occupant != null && occupant.getType() != Material.AIR) {
            return false;
        }
        inventory.setItem(slot, item);
        return true;
    }

    private static EquipmentSlot slotFor(Material material) {
        String name = material.name();
        if (name.endsWith("_HELMET") || name.endsWith("_HEAD") || name.endsWith("_SKULL")
                || material == Material.CARVED_PUMPKIN) {
            return EquipmentSlot.HEAD;
        }
        if (name.endsWith("_CHESTPLATE") || material == Material.ELYTRA) {
            return EquipmentSlot.CHEST;
        }
        if (name.endsWith("_LEGGINGS")) {
            return EquipmentSlot.LEGS;
        }
        if (name.endsWith("_BOOTS")) {
            return EquipmentSlot.FEET;
        }
        if (material == Material.SHIELD) {
            return EquipmentSlot.OFF_HAND;
        }
        return null;
    }
}
