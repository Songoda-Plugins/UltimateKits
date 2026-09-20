package com.songoda.ultimatekits.config;

import com.songoda.core.vortexcore.vinject.annotation.RegisterReloadHook;
import net.vortexdevelopment.vinject.annotation.yaml.Comment;
import net.vortexdevelopment.vinject.annotation.yaml.Key;
import net.vortexdevelopment.vinject.annotation.yaml.YamlConfiguration;
import org.bukkit.Material;

@RegisterReloadHook
@YamlConfiguration(file = "config.yml", path = "Interface")
public final class InterfaceSettings {

    @Key("Exit Button Material")
    @Comment("Material of the button that closes a menu.")
    private Material exitButtonMaterial = Material.OAK_DOOR;

    @Key("Buy Button Material")
    @Comment("Material of the button that buys a kit.")
    private Material buyButtonMaterial = Material.EMERALD;

    @Key("Glass Background")
    @Comment("Material filling the border background.")
    private Material glassBackground = Material.GRAY_STAINED_GLASS_PANE;

    @Key("Glass Edge")
    @Comment("Material marking the border edges.")
    private Material glassEdge = Material.BLUE_STAINED_GLASS_PANE;

    @Key("Glass Corner")
    @Comment("Material marking the border corners.")
    private Material glassCorner = Material.LIGHT_BLUE_STAINED_GLASS_PANE;

    @Key("Rainbow Glass")
    @Comment("Randomise the border colours, re-rolled every second while a selector menu is open.")
    private boolean rainbowGlass = false;

    @Key("No Glass Borders")
    @Comment("Drop the border in the player-facing menus and use the full nine-wide grid.")
    private boolean noGlassBorders = false;

    public Material exitButton() {
        return exitButtonMaterial;
    }

    public Material buyButton() {
        return buyButtonMaterial;
    }

    public Material glassBackground() {
        return glassBackground;
    }

    public Material glassEdge() {
        return glassEdge;
    }

    public Material glassCorner() {
        return glassCorner;
    }

    public boolean rainbowGlass() {
        return rainbowGlass;
    }

    public boolean noBorders() {
        return noGlassBorders;
    }
}
