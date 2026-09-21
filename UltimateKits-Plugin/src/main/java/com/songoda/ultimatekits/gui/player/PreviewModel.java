package com.songoda.ultimatekits.gui.player;

import com.songoda.core.vortexcore.text.MiniMessagePlaceholder;
import com.songoda.ultimatekits.api.kit.Kit;
import com.songoda.ultimatekits.api.kit.KitItem;
import com.songoda.ultimatekits.api.kit.RewardOptions;
import com.songoda.ultimatekits.config.GeneralSettingsView;
import com.songoda.ultimatekits.economy.Economy;
import com.songoda.ultimatekits.gui.ItemText;
import com.songoda.ultimatekits.gui.Texts;
import com.songoda.ultimatekits.hook.PlaceholderApiLore;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.List;

/**
 * Turns a kit's rewards into the items a player sees in the preview and on the roulette strip.
 */
public final class PreviewModel {

    private final GeneralSettingsView settings;
    private final Economy economy;
    private final Texts texts;
    private final ItemText itemText;

    public PreviewModel(GeneralSettingsView settings, Economy economy, Texts texts, ItemText itemText) {
        this.settings = settings;
        this.economy = economy;
        this.texts = texts;
        this.itemText = itemText;
    }

    public List<ItemStack> previewItems(Kit kit, Player viewer) {
        return kit.items().stream()
                .filter(reward -> settings.showCommandsInPreview() || reward instanceof KitItem.ItemReward)
                .map(reward -> icon(reward, viewer))
                .toList();
    }

    /**
     * One reward as the player sees it: the admin's display overrides on top of the reward's own
     * item, the viewer's name filled in, and the odds when they are not a certainty.
     */
    public ItemStack icon(KitItem reward, Player viewer) {
        RewardOptions options = reward.options();
        ItemStack icon = withViewerName(baseItem(reward, options), viewer);
        options.displayName().ifPresent(name -> itemText.name(icon, replaceViewerName(name, viewer)));
        options.displayLore().ifPresent(lore -> itemText.lore(icon, List.of(replaceViewerName(lore, viewer))));
        if (settings.showChanceInPreview() && !options.alwaysGiven()) {
            itemText.prependLore(icon, List.of(texts.text("Gui.Preview.Chance Lore",
                    new MiniMessagePlaceholder("value", options.chancePercent()))));
        }
        return applyPlaceholders(icon, viewer);
    }

    private static ItemStack applyPlaceholders(ItemStack icon, Player viewer) {
        ItemMeta meta = icon.getItemMeta();
        if (meta == null || !meta.hasLore()) {
            return icon;
        }
        meta.setLore(PlaceholderApiLore.apply(meta.getLore(), viewer));
        icon.setItemMeta(meta);
        return icon;
    }

    private ItemStack baseItem(KitItem reward, RewardOptions options) {
        if (options.displayItem().isPresent()) {
            return options.displayItem().get().clone();
        }
        if (reward instanceof KitItem.ItemReward item) {
            return item.item().clone();
        }
        if (reward instanceof KitItem.MoneyReward money) {
            return placeholderItem("Gui.Preview.Money Item Name",
                    new MiniMessagePlaceholder("amount", economy.format(money.amount())));
        }
        return placeholderItem("Gui.Preview.Command Item Name");
    }

    private ItemStack placeholderItem(String nameKey, MiniMessagePlaceholder... placeholders) {
        ItemStack item = new ItemStack(Material.PAPER);
        itemText.name(item, texts.text(nameKey, placeholders));
        return item;
    }

    private static ItemStack withViewerName(ItemStack item, Player viewer) {
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return item;
        }
        if (meta.hasDisplayName()) {
            meta.setDisplayName(replaceViewerName(meta.getDisplayName(), viewer));
        }
        if (meta.hasLore()) {
            meta.setLore(meta.getLore().stream().map(line -> replaceViewerName(line, viewer)).toList());
        }
        item.setItemMeta(meta);
        return item;
    }

    private static String replaceViewerName(String text, Player viewer) {
        return text.replace("{PLAYER}", viewer.getName()).replace("<PLAYER>", viewer.getName());
    }
}
