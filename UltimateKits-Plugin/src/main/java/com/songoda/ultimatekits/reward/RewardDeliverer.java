package com.songoda.ultimatekits.reward;

import com.songoda.core.vortexcore.text.MiniMessagePlaceholder;
import com.songoda.core.vortexcore.text.lang.Lang;
import com.songoda.ultimatekits.api.kit.Kit;
import com.songoda.ultimatekits.api.kit.KitItem;
import com.songoda.ultimatekits.config.GeneralSettingsView;
import com.songoda.ultimatekits.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class RewardDeliverer {

    private final Economy economy;
    private final ArmorEquipper equipper;
    private final GeneralSettingsView settings;
    private final Logger logger;

    public RewardDeliverer(Economy economy, ArmorEquipper equipper, GeneralSettingsView settings, Logger logger) {
        this.economy = economy;
        this.equipper = equipper;
        this.settings = settings;
        this.logger = logger;
    }

    public void deliver(Player player, Kit kit, List<KitItem> rewards) {
        for (KitItem reward : rewards) {
            if (reward instanceof KitItem.ItemReward item) {
                giveItem(player, item);
            } else if (reward instanceof KitItem.CommandReward command) {
                runCommand(player, kit, command);
            } else if (reward instanceof KitItem.MoneyReward money) {
                giveMoney(player, kit, money);
            }
        }
    }

    private void giveItem(Player player, KitItem.ItemReward reward) {
        ItemStack item = withPlaceholders(reward.item(), player);
        if (settings.autoEquipArmor() && equipper.tryEquip(player, item)) {
            return;
        }
        Map<Integer, ItemStack> overflow = player.getInventory().addItem(item);
        for (ItemStack left : overflow.values()) {
            player.getWorld().dropItem(player.getLocation(), left);
        }
    }

    private void runCommand(Player player, Kit kit, KitItem.CommandReward reward) {
        String command = replacePlaceholders(reward.command(), player);
        try {
            if (!Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command)) {
                logger.warning(() -> "Kit " + kit.key() + ": reward command failed: " + command);
            }
        } catch (RuntimeException e) {
            logger.log(Level.WARNING, e, () -> "Kit " + kit.key() + ": reward command failed: " + command);
        }
    }

    private void giveMoney(Player player, Kit kit, KitItem.MoneyReward reward) {
        if (!economy.deposit(player, reward.amount())) {
            logger.warning(() -> "Kit " + kit.key() + ": money reward of " + reward.amount().toPlainString()
                    + " was not paid out to " + player.getName() + "; the economy refused the deposit");
            return;
        }
        Lang.send(player, "General.Money Received",
                new MiniMessagePlaceholder("amount", economy.format(reward.amount())));
    }

    private static ItemStack withPlaceholders(ItemStack source, Player player) {
        ItemStack item = source.clone();
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return item;
        }
        if (meta.hasDisplayName()) {
            meta.setDisplayName(replacePlaceholders(meta.getDisplayName(), player));
        }
        if (meta.hasLore()) {
            meta.setLore(meta.getLore().stream().map(line -> replacePlaceholders(line, player)).toList());
        }
        item.setItemMeta(meta);
        return item;
    }

    private static String replacePlaceholders(String text, Player player) {
        return text.replace("{player}", player.getName())
                .replace("{PLAYER}", player.getName())
                .replace("<PLAYER>", player.getName());
    }
}
