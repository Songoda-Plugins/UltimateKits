package com.songoda.ultimatekits.category;

import com.songoda.ultimatekits.api.kit.KitCategory;
import net.vortexdevelopment.vinject.annotation.yaml.Key;
import net.vortexdevelopment.vinject.annotation.yaml.YamlId;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.jspecify.annotations.NonNull;

public final class CategoryDefinition implements KitCategory {

    private static final Material DEFAULT_ICON = Material.CHEST;

    @YamlId
    private String key;

    @Key("Display Name")
    private String displayName;

    @Key("Icon")
    private ItemStack icon;

    public static CategoryDefinition of(String key, String displayName) {
        CategoryDefinition category = new CategoryDefinition();
        category.key = key;
        category.displayName = displayName;
        return category;
    }

    @Override
    public @NonNull String key() {
        return key;
    }

    @Override
    public @NonNull String displayName() {
        return displayName == null ? key : displayName;
    }

    public void setDisplayName(String displayName) {
        this.displayName = displayName;
    }

    @Override
    public @NonNull ItemStack icon() {
        return icon == null ? new ItemStack(DEFAULT_ICON) : icon.clone();
    }

    public void setIcon(ItemStack icon) {
        this.icon = icon == null ? null : icon.clone();
    }
}
