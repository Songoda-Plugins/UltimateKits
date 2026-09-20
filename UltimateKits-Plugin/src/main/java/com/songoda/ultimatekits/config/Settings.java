package com.songoda.ultimatekits.config;

import net.vortexdevelopment.vinject.annotation.component.Component;
import org.bukkit.Material;
import org.bukkit.Particle;

import java.util.List;
import java.util.Optional;

@Component
public final class Settings implements GeneralSettingsView, InterfaceSettingsView, HologramSettingsView,
        ParticleSettingsView {

    private final GeneralSettings general;
    private final InterfaceSettings userInterface;
    private final HologramSettings hologram;
    private final ParticleSettings particles;

    public Settings(GeneralSettings general, InterfaceSettings userInterface, HologramSettings hologram,
                    ParticleSettings particles) {
        this.general = general;
        this.userInterface = userInterface;
        this.hologram = hologram;
        this.particles = particles;
    }

    @Override
    public boolean requireInventorySpace() {
        return general.requireInventorySpace();
    }

    @Override
    public boolean autoEquipArmor() {
        return general.autoEquipArmor();
    }

    @Override
    public boolean playClaimSound() {
        return general.playSoundOnClaim();
    }

    @Override
    public boolean requirePreviewPermission() {
        return general.requirePreviewPermission();
    }

    @Override
    public String currencySymbol() {
        return general.currencySymbol();
    }

    @Override
    public boolean showCommandsInPreview() {
        return general.showCommandsInPreview();
    }

    @Override
    public boolean showChanceInPreview() {
        return general.showChanceInPreview();
    }

    @Override
    public Optional<String> starterKitKey() {
        return general.starterKitKey();
    }

    @Override
    public Material keyMaterial() {
        return general.keyMaterial();
    }

    @Override
    public double rouletteDurationMultiplier() {
        return general.rouletteDurationMultiplier();
    }

    @Override
    public Material exitButton() {
        return userInterface.exitButton();
    }

    @Override
    public Material buyButton() {
        return userInterface.buyButton();
    }

    @Override
    public Material glassBackground() {
        return userInterface.glassBackground();
    }

    @Override
    public Material glassEdge() {
        return userInterface.glassEdge();
    }

    @Override
    public Material glassCorner() {
        return userInterface.glassCorner();
    }

    @Override
    public boolean rainbowGlass() {
        return userInterface.rainbowGlass();
    }

    @Override
    public boolean noBorders() {
        return userInterface.noBorders();
    }

    @Override
    public List<String> lines() {
        return hologram.lines();
    }

    @Override
    public Particle type() {
        return particles.type();
    }

    @Override
    public int amount() {
        return particles.amount();
    }
}
