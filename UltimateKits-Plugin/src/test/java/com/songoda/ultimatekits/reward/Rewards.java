package com.songoda.ultimatekits.reward;

import com.songoda.ultimatekits.api.kit.KitItem;
import com.songoda.ultimatekits.api.kit.RewardOptions;
import org.bukkit.inventory.ItemStack;

import java.math.BigDecimal;
import java.util.Optional;

final class Rewards {

    private Rewards() {
    }

    static RewardOptions chance(int percent) {
        return new RewardOptions(percent, Optional.empty(), Optional.empty(), Optional.empty());
    }

    static KitItem command(String command) {
        return new KitItem.CommandReward(command, RewardOptions.defaults());
    }

    static KitItem command(String command, int chancePercent) {
        return new KitItem.CommandReward(command, chance(chancePercent));
    }

    static KitItem money(double amount) {
        return new KitItem.MoneyReward(BigDecimal.valueOf(amount), RewardOptions.defaults());
    }

    static KitItem item(ItemStack stack) {
        return new KitItem.ItemReward(stack, RewardOptions.defaults());
    }
}
