package com.songoda.ultimatekits.api.kit;

import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.math.BigDecimal;

/**
 * A single reward granted when a kit is given, with its odds and display options.
 */
public sealed interface KitItem permits KitItem.ItemReward, KitItem.CommandReward, KitItem.MoneyReward {

    /**
     * Returns the presentation and odds for this reward.
     *
     * @return this reward's options
     */
    @NotNull RewardOptions options();

    /**
     * A reward that gives the player an item.
     *
     * @param item the item to give
     * @param options the reward's presentation and odds
     */
    record ItemReward(@NotNull ItemStack item, @NotNull RewardOptions options) implements KitItem {}

    /**
     * A reward that runs a console command for the player, without a leading slash and with
     * {@code {player}} replaced by the recipient's name.
     *
     * @param command the command to run
     * @param options the reward's presentation and odds
     */
    record CommandReward(@NotNull String command, @NotNull RewardOptions options) implements KitItem {}

    /**
     * A reward that pays the player a sum of money through the server's economy.
     *
     * @param amount the amount to pay
     * @param options the reward's presentation and odds
     */
    record MoneyReward(@NotNull BigDecimal amount, @NotNull RewardOptions options) implements KitItem {}
}
