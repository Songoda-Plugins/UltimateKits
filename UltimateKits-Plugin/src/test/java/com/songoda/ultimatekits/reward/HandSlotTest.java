package com.songoda.ultimatekits.reward;

import org.bukkit.Material;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import static org.assertj.core.api.Assertions.assertThat;

class HandSlotTest {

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
    void takesExactlyOneAndLeavesTheRest() {
        ItemStack stack = new ItemStack(Material.TRIPWIRE_HOOK, 5);
        player.getInventory().setItem(EquipmentSlot.HAND, stack);

        assertThat(HandSlot.consumeOne(player, EquipmentSlot.HAND, stack)).isTrue();

        assertThat(held().getAmount()).isEqualTo(4);
    }

    @Test
    void theLastOneEmptiesTheSlot() {
        ItemStack stack = new ItemStack(Material.TRIPWIRE_HOOK);
        player.getInventory().setItem(EquipmentSlot.HAND, stack);

        assertThat(HandSlot.consumeOne(player, EquipmentSlot.HAND, stack)).isTrue();

        assertThat(held()).matches(item -> item == null || item.getType() == Material.AIR);
    }

    @Test
    void anEmptySlotTakesNothing() {
        assertThat(HandSlot.consumeOne(player, EquipmentSlot.HAND, new ItemStack(Material.TRIPWIRE_HOOK)))
                .isFalse();
    }

    /**
     * Design 6.2's "cannot happen" branch: no substitute is taken when the slot no longer holds
     * what the give pipeline was asked about.
     */
    @Test
    void aDifferentItemInTheSlotIsLeftAlone() {
        player.getInventory().setItem(EquipmentSlot.HAND, new ItemStack(Material.DIAMOND, 5));

        assertThat(HandSlot.consumeOne(player, EquipmentSlot.HAND, new ItemStack(Material.TRIPWIRE_HOOK)))
                .isFalse();

        assertThat(held()).isEqualTo(new ItemStack(Material.DIAMOND, 5));
    }

    /**
     * The expected stack is the one read before the give ran, so its amount is whatever the player
     * held then; only the item has to match.
     */
    @Test
    void theExpectedAmountDoesNotHaveToMatch() {
        player.getInventory().setItem(EquipmentSlot.HAND, new ItemStack(Material.TRIPWIRE_HOOK, 3));

        assertThat(HandSlot.consumeOne(player, EquipmentSlot.HAND, new ItemStack(Material.TRIPWIRE_HOOK, 9)))
                .isTrue();

        assertThat(held().getAmount()).isEqualTo(2);
    }

    @Test
    void eachHandIsItsOwnSlot() {
        ItemStack stack = new ItemStack(Material.TRIPWIRE_HOOK, 2);
        player.getInventory().setItem(EquipmentSlot.OFF_HAND, stack);

        assertThat(HandSlot.consumeOne(player, EquipmentSlot.HAND, stack)).isFalse();
        assertThat(HandSlot.consumeOne(player, EquipmentSlot.OFF_HAND, stack)).isTrue();

        assertThat(player.getInventory().getItem(EquipmentSlot.OFF_HAND).getAmount()).isEqualTo(1);
    }

    private ItemStack held() {
        return player.getInventory().getItem(EquipmentSlot.HAND);
    }
}
