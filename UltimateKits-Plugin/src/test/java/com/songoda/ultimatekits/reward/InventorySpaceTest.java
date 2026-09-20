package com.songoda.ultimatekits.reward;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class InventorySpaceTest {

    private ServerMock server;
    private PlayerInventory inventory;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        PlayerMock player = server.addPlayer();
        inventory = player.getInventory();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void anEmptyInventoryHasThirtySixFreeSlots() {
        assertThat(InventorySpace.freeSlots(inventory)).isEqualTo(36);
    }

    @Test
    void armourAndOffhandSlotsAreNotCounted() {
        inventory.setHelmet(new ItemStack(Material.DIAMOND_HELMET));
        inventory.setChestplate(new ItemStack(Material.DIAMOND_CHESTPLATE));
        inventory.setLeggings(new ItemStack(Material.DIAMOND_LEGGINGS));
        inventory.setBoots(new ItemStack(Material.DIAMOND_BOOTS));
        inventory.setItemInOffHand(new ItemStack(Material.SHIELD));

        assertThat(InventorySpace.freeSlots(inventory)).isEqualTo(36);
    }

    @Test
    void occupiedStorageSlotsReduceTheFreeCount() {
        inventory.setItem(0, new ItemStack(Material.STONE));
        inventory.setItem(35, new ItemStack(Material.STONE));

        assertThat(InventorySpace.freeSlots(inventory)).isEqualTo(34);
    }

    @Test
    void anOversizedStackNeedsOneSlotPerMaxStack() {
        ItemStack stone = new ItemStack(Material.STONE, 128);

        assertThat(InventorySpace.slotsNeeded(List.of(Rewards.item(stone)))).isEqualTo(2);
    }

    @Test
    void aPartialSecondStackStillNeedsItsOwnSlot() {
        ItemStack stone = new ItemStack(Material.STONE, 65);

        assertThat(InventorySpace.slotsNeeded(List.of(Rewards.item(stone)))).isEqualTo(2);
    }

    @Test
    void commandAndMoneyRewardsNeedNoSlots() {
        assertThat(InventorySpace.slotsNeeded(List.of(Rewards.command("say hi"), Rewards.money(10)))).isZero();
    }

    @Test
    void fitsComparesFreeSlotsAgainstNeededSlots() {
        List<com.songoda.ultimatekits.api.kit.KitItem> rewards =
                List.of(Rewards.item(new ItemStack(Material.STONE, 128)));

        assertThat(InventorySpace.fits(inventory, rewards)).isTrue();

        for (int slot = 0; slot < 35; slot++) {
            inventory.setItem(slot, new ItemStack(Material.DIRT));
        }

        assertThat(InventorySpace.fits(inventory, rewards)).isFalse();
    }
}
