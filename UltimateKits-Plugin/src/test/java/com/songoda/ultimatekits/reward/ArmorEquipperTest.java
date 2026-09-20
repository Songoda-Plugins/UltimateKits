package com.songoda.ultimatekits.reward;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import static org.assertj.core.api.Assertions.assertThat;

class ArmorEquipperTest {

    private final ArmorEquipper equipper = new ArmorEquipper();

    private ServerMock server;
    private PlayerMock player;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        player = server.addPlayer();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void aHelmetGoesIntoAnEmptyHelmetSlot() {
        ItemStack helmet = new ItemStack(Material.DIAMOND_HELMET);

        assertThat(equipper.tryEquip(player, helmet)).isTrue();
        assertThat(player.getInventory().getHelmet()).isEqualTo(helmet);
    }

    @Test
    void aHelmetIsNotEquippedWhenTheSlotIsOccupied() {
        ItemStack worn = new ItemStack(Material.IRON_HELMET);
        player.getInventory().setHelmet(worn);

        assertThat(equipper.tryEquip(player, new ItemStack(Material.DIAMOND_HELMET))).isFalse();
        assertThat(player.getInventory().getHelmet()).isEqualTo(worn);
    }

    @Test
    void aSwordIsNeverEquipped() {
        assertThat(equipper.tryEquip(player, new ItemStack(Material.DIAMOND_SWORD))).isFalse();
    }

    @Test
    void chestplateLeggingsAndBootsGoIntoTheirOwnSlots() {
        assertThat(equipper.tryEquip(player, new ItemStack(Material.DIAMOND_CHESTPLATE))).isTrue();
        assertThat(equipper.tryEquip(player, new ItemStack(Material.DIAMOND_LEGGINGS))).isTrue();
        assertThat(equipper.tryEquip(player, new ItemStack(Material.DIAMOND_BOOTS))).isTrue();

        assertThat(player.getInventory().getChestplate()).isNotNull();
        assertThat(player.getInventory().getLeggings()).isNotNull();
        assertThat(player.getInventory().getBoots()).isNotNull();
    }

    @Test
    void anElytraGoesIntoTheChestSlot() {
        assertThat(equipper.tryEquip(player, new ItemStack(Material.ELYTRA))).isTrue();
        assertThat(player.getInventory().getChestplate()).isNotNull();
    }

    @Test
    void aShieldGoesIntoTheOffHand() {
        assertThat(equipper.tryEquip(player, new ItemStack(Material.SHIELD))).isTrue();
        assertThat(player.getInventory().getItemInOffHand().getType()).isEqualTo(Material.SHIELD);
    }

    @Test
    void aSkullGoesIntoTheHelmetSlot() {
        assertThat(equipper.tryEquip(player, new ItemStack(Material.PLAYER_HEAD))).isTrue();
        assertThat(player.getInventory().getHelmet()).isNotNull();
    }
}
