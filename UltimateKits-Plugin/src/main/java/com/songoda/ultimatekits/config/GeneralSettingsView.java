package com.songoda.ultimatekits.config;

import org.bukkit.Material;

import java.util.Optional;

public interface GeneralSettingsView {

    boolean requireInventorySpace();

    boolean autoEquipArmor();

    boolean playClaimSound();

    boolean requirePreviewPermission();

    String currencySymbol();

    boolean showCommandsInPreview();

    boolean showChanceInPreview();

    Optional<String> starterKitKey();

    Material keyMaterial();

    double rouletteDurationMultiplier();
}
