package com.songoda.ultimatekits.crate;

import com.songoda.core.compatibility.EnchantmentResolver;
import com.songoda.core.text.MiniMessagePlaceholder;
import com.songoda.ultimatekits.api.key.CrateDefinition;
import com.songoda.ultimatekits.api.kit.Kit;
import com.songoda.ultimatekits.gui.ItemText;
import com.songoda.ultimatekits.gui.Texts;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Builds crate items and reads the tag back off them. The legacy plugin recognised a crate by its
 * first lore line; design 7 row 3 replaces that with persistent data.
 */
public final class CrateItems {

    private static final Material MATERIAL = Material.CHEST;

    private final NamespacedKey kitTag;
    private final NamespacedKey definitionTag;
    private final Texts texts;
    private final ItemText itemText;

    public CrateItems(Plugin plugin, Texts texts, ItemText itemText) {
        this.kitTag = new NamespacedKey(plugin, "crate_kit");
        this.definitionTag = new NamespacedKey(plugin, "crate_definition");
        this.texts = texts;
        this.itemText = itemText;
    }

    public ItemStack create(Kit kit, CrateDefinition definition, int amount) {
        ItemStack item = new ItemStack(MATERIAL, amount);
        itemText.name(item, texts.text("Items.Crate.Name",
                new MiniMessagePlaceholder("kit", kit.displayName()),
                new MiniMessagePlaceholder("value", definition.name())));
        itemText.lore(item, lore(definition));
        ItemMeta meta = item.getItemMeta();
        PersistentDataContainer data = meta.getPersistentDataContainer();
        data.set(kitTag, PersistentDataType.STRING, kit.key());
        data.set(definitionTag, PersistentDataType.STRING, definition.name());
        meta.addEnchant(EnchantmentResolver.resolve("unbreaking"), 1, true);
        meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        item.setItemMeta(meta);
        return item;
    }

    public Optional<CrateTag> read(@Nullable ItemStack item) {
        if (item == null || item.getType() != MATERIAL || !item.hasItemMeta()) {
            return Optional.empty();
        }
        PersistentDataContainer data = item.getItemMeta().getPersistentDataContainer();
        String kit = data.get(kitTag, PersistentDataType.STRING);
        String definition = data.get(definitionTag, PersistentDataType.STRING);
        if (kit == null || definition == null) {
            return Optional.empty();
        }
        return Optional.of(new CrateTag(kit, definition));
    }

    private List<String> lore(CrateDefinition definition) {
        List<String> lines = new ArrayList<>(texts.lines("Items.Crate.Lore",
                new MiniMessagePlaceholder("value", definition.name())));
        lines.add(texts.text(definition.itemCount().isPresent() ? "Items.Crate.Gives Some" : "Items.Crate.Gives All"));
        if (definition.kitMultiplier() > 1) {
            lines.add(texts.text("Items.Crate.Gives Multiple",
                    new MiniMessagePlaceholder("amount", definition.kitMultiplier())));
        }
        return lines;
    }
}
