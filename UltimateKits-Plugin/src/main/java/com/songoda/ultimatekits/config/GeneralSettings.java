package com.songoda.ultimatekits.config;

import com.songoda.core.vortexcore.vinject.annotation.RegisterReloadHook;
import net.vortexdevelopment.vinject.annotation.yaml.Comment;
import net.vortexdevelopment.vinject.annotation.yaml.Key;
import net.vortexdevelopment.vinject.annotation.yaml.YamlConfiguration;
import org.bukkit.Material;

import java.util.Optional;

@RegisterReloadHook
@YamlConfiguration(file = "config.yml", path = "General")
public final class GeneralSettings {

    @Key("Show Commands In Preview")
    @Comment("Show command rewards as paper items in the preview menu.")
    private boolean showCommandsInPreview = true;

    @Key("Show Chance In Preview")
    @Comment("Prepend 'Chance: N%' to the lore of rewards that do not always drop.")
    private boolean showChanceInPreview = true;

    @Key("Play Sound On Claim")
    @Comment("Play a level-up sound when a kit is handed out.")
    private boolean playSoundOnClaim = true;

    @Key("Require Inventory Space")
    @Comment("Refuse a kit when the player has fewer free slots than the kit needs.")
    private boolean requireInventorySpace = true;

    @Key("Auto Equip Armor")
    @Comment("Move armor, heads, elytra and shields from a kit into the matching empty equipment slot.")
    private boolean autoEquipArmor = true;

    @Key("Require Preview Permission")
    @Comment({"Hide kits from players who lack ultimatekits.preview.<kit>.",
            "Off by default: every kit that is not hidden is visible to everyone."})
    private boolean requirePreviewPermission = false;

    private static final String DEFAULT_CURRENCY_SYMBOL = "$";

    @Key("Currency Symbol")
    @Comment("Prefixed to every price and money reward.")
    private String currencySymbol = DEFAULT_CURRENCY_SYMBOL;

    @Key("Starter Kit")
    @Comment({"Key of the kit given to a player on their first join.",
            "Leave empty to give nothing. Usually combined with the kit's hidden flag."})
    private String starterKit = "";

    @Key("Key Material")
    @Comment("Material of the physical key items handed out by /kitadmin key.")
    private Material keyMaterial = Material.TRIPWIRE_HOOK;

    @Key("Roulette Duration Multiplier")
    @Comment("Stretches or shortens the roulette animation. 1.0 is the default length.")
    private double rouletteDurationMultiplier = 1.0;

    public boolean showCommandsInPreview() {
        return showCommandsInPreview;
    }

    public boolean showChanceInPreview() {
        return showChanceInPreview;
    }

    public boolean playSoundOnClaim() {
        return playSoundOnClaim;
    }

    public boolean requireInventorySpace() {
        return requireInventorySpace;
    }

    public boolean autoEquipArmor() {
        return autoEquipArmor;
    }

    public boolean requirePreviewPermission() {
        return requirePreviewPermission;
    }

    public String currencySymbol() {
        return currencySymbol == null ? DEFAULT_CURRENCY_SYMBOL : currencySymbol;
    }

    public Optional<String> starterKitKey() {
        return starterKit == null || starterKit.isBlank() ? Optional.empty() : Optional.of(starterKit);
    }

    public Material keyMaterial() {
        return keyMaterial;
    }

    public double rouletteDurationMultiplier() {
        return rouletteDurationMultiplier;
    }
}
