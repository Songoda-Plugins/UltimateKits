package com.songoda.ultimatekits.gui.admin;

import com.songoda.core.vortexcore.text.MiniMessagePlaceholder;
import com.songoda.ultimatekits.api.kit.KitItem;
import com.songoda.ultimatekits.api.kit.RewardOptions;
import com.songoda.ultimatekits.economy.Economy;
import com.songoda.ultimatekits.gui.ItemText;
import com.songoda.ultimatekits.gui.Texts;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.Nullable;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * What a kit reward looks like in the editor's item area, and the papers that stand in for command
 * and money rewards.
 *
 * <p>A marker is recognised by its persistent data alone. The legacy editor matched on the paper's
 * display name, which turned any renamed paper an admin dragged in into a command reward.
 *
 * <p>Only the function-mode grid is decorated. The item area is handed back to the admin on every
 * close (design 6.1), so anything written onto a real item there is something the admin ends up
 * holding; in move mode the grid therefore shows the reward's own stack, untouched.
 */
public final class EditorItemLore {

    public static final int MAX_CHANCE = 100;
    public static final int CHANCE_STEP = 5;

    private final NamespacedKey commandTag;
    private final NamespacedKey moneyTag;
    private final Economy economy;
    private final Texts texts;
    private final ItemText itemText;

    public EditorItemLore(Plugin plugin, Economy economy, Texts texts, ItemText itemText) {
        this.commandTag = new NamespacedKey(plugin, "editor_command");
        this.moneyTag = new NamespacedKey(plugin, "editor_money");
        this.economy = economy;
        this.texts = texts;
        this.itemText = itemText;
    }

    public ItemStack decorate(KitItem reward, boolean functionMode) {
        ItemStack icon = iconFor(reward);
        if (functionMode) {
            itemText.lore(icon, optionLines(reward.options()));
        }
        return icon;
    }

    public ItemStack commandMarker(String command) {
        ItemStack marker = new ItemStack(Material.PAPER);
        itemText.name(marker, texts.text("Gui.Preview.Command Item Name"));
        itemText.lore(marker, List.of(texts.text("Gui.Editor.Command Lore",
                new MiniMessagePlaceholder("value", command))));
        return tagged(marker, commandTag, command);
    }

    public ItemStack moneyMarker(BigDecimal amount) {
        ItemStack marker = new ItemStack(Material.PAPER);
        itemText.name(marker, texts.text("Gui.Preview.Money Item Name",
                new MiniMessagePlaceholder("amount", economy.format(amount))));
        return tagged(marker, moneyTag, amount.toPlainString());
    }

    public Optional<KitItem> fromMarker(@Nullable ItemStack stack) {
        if (stack == null || !stack.hasItemMeta()) {
            return Optional.empty();
        }
        PersistentDataContainer data = stack.getItemMeta().getPersistentDataContainer();
        String command = data.get(commandTag, PersistentDataType.STRING);
        if (command != null) {
            return Optional.of(new KitItem.CommandReward(command, RewardOptions.defaults()));
        }
        String money = data.get(moneyTag, PersistentDataType.STRING);
        if (money == null) {
            return Optional.empty();
        }
        return Optional.of(new KitItem.MoneyReward(new BigDecimal(money), RewardOptions.defaults()));
    }

    public boolean isMarker(@Nullable ItemStack stack) {
        return fromMarker(stack).isPresent();
    }

    /**
     * A reward that is always given is shown as 100 %, which is also what the next shift-click
     * steps down from.
     */
    public static int shownChance(RewardOptions options) {
        return options.alwaysGiven() ? MAX_CHANCE : options.chancePercent();
    }

    public static int raiseChance(RewardOptions options) {
        int chance = shownChance(options);
        return chance >= MAX_CHANCE ? CHANCE_STEP : chance + CHANCE_STEP;
    }

    public static int lowerChance(RewardOptions options) {
        int chance = shownChance(options);
        return chance <= CHANCE_STEP ? MAX_CHANCE : chance - CHANCE_STEP;
    }

    private ItemStack iconFor(KitItem reward) {
        if (reward instanceof KitItem.CommandReward command) {
            return commandMarker(command.command());
        }
        if (reward instanceof KitItem.MoneyReward money) {
            return moneyMarker(money.amount());
        }
        return ((KitItem.ItemReward) reward).item().clone();
    }

    private List<String> optionLines(RewardOptions options) {
        List<String> lines = new ArrayList<>();
        lines.add(texts.text("Gui.Editor.Item Separator"));
        lines.add(texts.text("Gui.Editor.Item Chance",
                new MiniMessagePlaceholder("value", shownChance(options))));
        lines.add(line("Gui.Editor.Item Display Item", options.displayItem().map(item -> item.getType().name())));
        lines.add(line("Gui.Editor.Item Display Name", options.displayName()));
        lines.add(line("Gui.Editor.Item Display Lore", options.displayLore()));
        lines.addAll(texts.lines("Gui.Editor.Item Function Lore"));
        return lines;
    }

    private String line(String key, Optional<String> value) {
        return texts.text(key, new MiniMessagePlaceholder("value",
                value.orElseGet(() -> texts.text("Gui.Editor.Unset"))));
    }

    private static ItemStack tagged(ItemStack marker, NamespacedKey tag, String value) {
        ItemMeta meta = marker.getItemMeta();
        meta.getPersistentDataContainer().set(tag, PersistentDataType.STRING, value);
        marker.setItemMeta(meta);
        return marker;
    }
}
