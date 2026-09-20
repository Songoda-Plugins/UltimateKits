package com.songoda.ultimatekits.config;

import org.bukkit.Material;
import org.bukkit.Particle;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SettingsDefaultsTest {

    private final Settings settings = new Settings(new GeneralSettings(), new InterfaceSettings(),
            new HologramSettings(), new ParticleSettings());

    @Test
    void generalDefaults() {
        assertThat(settings.showCommandsInPreview()).isTrue();
        assertThat(settings.showChanceInPreview()).isTrue();
        assertThat(settings.playClaimSound()).isTrue();
        assertThat(settings.requireInventorySpace()).isTrue();
        assertThat(settings.autoEquipArmor()).isTrue();
        assertThat(settings.requirePreviewPermission()).isFalse();
        assertThat(settings.currencySymbol()).isEqualTo("$");
        assertThat(settings.starterKitKey()).isEmpty();
        assertThat(settings.keyMaterial()).isEqualTo(Material.TRIPWIRE_HOOK);
        assertThat(settings.rouletteDurationMultiplier()).isEqualTo(1.0);
    }

    @Test
    void interfaceDefaults() {
        assertThat(settings.exitButton()).isEqualTo(Material.OAK_DOOR);
        assertThat(settings.buyButton()).isEqualTo(Material.EMERALD);
        assertThat(settings.glassBackground()).isEqualTo(Material.GRAY_STAINED_GLASS_PANE);
        assertThat(settings.glassEdge()).isEqualTo(Material.BLUE_STAINED_GLASS_PANE);
        assertThat(settings.glassCorner()).isEqualTo(Material.LIGHT_BLUE_STAINED_GLASS_PANE);
        assertThat(settings.rainbowGlass()).isFalse();
        assertThat(settings.noBorders()).isFalse();
    }

    @Test
    void hologramDefaults() {
        assertThat(settings.lines()).containsExactly("<title>", "<action>", "<preview>");
    }

    @Test
    void particleDefaults() {
        assertThat(settings.type()).isEqualTo(Particle.WITCH);
        assertThat(settings.amount()).isEqualTo(25);
    }
}
