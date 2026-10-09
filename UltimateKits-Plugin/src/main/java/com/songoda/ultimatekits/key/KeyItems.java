package com.songoda.ultimatekits.key;

import com.songoda.core.compatibility.EnchantmentResolver;
import com.songoda.core.text.MiniMessagePlaceholder;
import com.songoda.ultimatekits.api.key.KeyDefinition;
import com.songoda.ultimatekits.api.kit.Kit;
import com.songoda.ultimatekits.config.GeneralSettingsView;
import com.songoda.ultimatekits.gui.ItemText;
import com.songoda.ultimatekits.gui.Texts;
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
 * Builds key items and reads the tag back off them. Design 7 row 3: a key is recognised by its
 * persistent data alone, never by its lore, so renaming a key in the language file cannot turn a
 * player's keys into ordinary tripwire hooks.
 */
public final class KeyItems {

    static final String ANY_KIT = "*";

    private final NamespacedKey kitTag;
    private final NamespacedKey definitionTag;
    private final GeneralSettingsView settings;
    private final Texts texts;
    private final ItemText itemText;

    public KeyItems(Plugin plugin, GeneralSettingsView settings, Texts texts, ItemText itemText) {
        this.kitTag = new NamespacedKey(plugin, "key_kit");
        this.definitionTag = new NamespacedKey(plugin, "key_definition");
        this.settings = settings;
        this.texts = texts;
        this.itemText = itemText;
    }

    public ItemStack create(Optional<Kit> kit, KeyDefinition definition, int amount) {
        ItemStack item = new ItemStack(settings.keyMaterial(), amount);
        itemText.name(item, name(kit));
        itemText.lore(item, lore(kit, definition));
        ItemMeta meta = item.getItemMeta();
        PersistentDataContainer data = meta.getPersistentDataContainer();
        data.set(kitTag, PersistentDataType.STRING, kit.map(Kit::key).orElse(ANY_KIT));
        data.set(definitionTag, PersistentDataType.STRING, definition.name());
        if (definition.glow()) {
            meta.addEnchant(EnchantmentResolver.resolve("unbreaking"), 1, true);
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        }
        item.setItemMeta(meta);
        return item;
    }

    public Optional<KeyTag> read(@Nullable ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return Optional.empty();
        }
        PersistentDataContainer data = item.getItemMeta().getPersistentDataContainer();
        String kit = data.get(kitTag, PersistentDataType.STRING);
        String definition = data.get(definitionTag, PersistentDataType.STRING);
        if (kit == null || definition == null) {
            return Optional.empty();
        }
        return Optional.of(new KeyTag(ANY_KIT.equals(kit) ? Optional.empty() : Optional.of(kit), definition));
    }

    private String name(Optional<Kit> kit) {
        return kit.map(bound -> texts.text("Items.Key.Name", new MiniMessagePlaceholder("kit", bound.displayName())))
                .orElseGet(() -> texts.text("Items.Key.Any Name"));
    }

    private List<String> lore(Optional<Kit> kit, KeyDefinition definition) {
        List<String> lines = new ArrayList<>(instructions(kit, definition));
        lines.add(texts.text(definition.itemCount().isPresent() ? "Items.Key.Gives Some" : "Items.Key.Gives All"));
        if (definition.kitMultiplier() > 1) {
            lines.add(texts.text("Items.Key.Gives Multiple",
                    new MiniMessagePlaceholder("amount", definition.kitMultiplier())));
        }
        return lines;
    }

    /**
     * A wildcard key gets its own lines rather than a kit name standing in for the kit, because
     * "a Any kit" is not a sentence.
     */
    private List<String> instructions(Optional<Kit> kit, KeyDefinition definition) {
        MiniMessagePlaceholder name = new MiniMessagePlaceholder("value", definition.name());
        return kit.map(bound -> texts.lines("Items.Key.Lore", name,
                        new MiniMessagePlaceholder("kit", bound.displayName())))
                .orElseGet(() -> texts.lines("Items.Key.Any Lore", name));
    }
}
