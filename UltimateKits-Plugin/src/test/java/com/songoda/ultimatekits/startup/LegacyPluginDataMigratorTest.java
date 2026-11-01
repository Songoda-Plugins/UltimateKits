package com.songoda.ultimatekits.startup;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.Logger;

import static org.assertj.core.api.Assertions.assertThat;

class LegacyPluginDataMigratorTest {

    private static final String FIXTURE = "/legacy-4.10.0-paper-26.1.2/";

    @TempDir
    Path dataFolder;

    @BeforeEach
    void setUp() {
        MockBukkit.mock();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void convertsLegacyDefinitionsSettingsAndCategoriesWithBackupAndIdempotence()
            throws IOException, URISyntaxException {
        copyFixture("keys.yml", "crates.yml", "config.yml", "category.yml", "data.yml", "database.yml");
        Files.writeString(dataFolder.resolve("kit.yml"), "Kits: {}\n");

        LegacyPluginDataMigrator migrator = new LegacyPluginDataMigrator(Logger.getLogger("legacy-migration-test"));

        assertThat(migrator.migrate(dataFolder)).isTrue();

        YamlConfiguration categories = YamlConfiguration.loadConfiguration(dataFolder.resolve("categories.yml").toFile());
        assertThat(categories.getString("Categories.Utilities.Display Name")).isEqualTo("<green>Utilities");
        assertThat(categories.getString("Categories.Utilities.Icon.Material")).isEqualTo("CHEST");

        YamlConfiguration keys = YamlConfiguration.loadConfiguration(dataFolder.resolve("keys.yml").toFile());
        assertThat(keys.getInt("Keys.Regular.Item Count")).isEqualTo(3);
        assertThat(keys.getInt("Keys.Regular.Kit Multiplier")).isEqualTo(1);
        assertThat(keys.getInt("Keys.Regular.Amount Overrides.tools")).isEqualTo(2);
        assertThat(keys.getInt("Keys.Ultra.Item Count")).isZero();
        assertThat(keys.getBoolean("Keys.Insane.Glow")).isTrue();

        YamlConfiguration crates = YamlConfiguration.loadConfiguration(dataFolder.resolve("crates.yml").toFile());
        assertThat(crates.getInt("Crates.Regular.Amount Overrides.tools")).isEqualTo(2);
        assertThat(crates.getInt("Crates.Insane.Kit Multiplier")).isEqualTo(2);

        YamlConfiguration config = YamlConfiguration.loadConfiguration(dataFolder.resolve("config.yml").toFile());
        assertThat(config.getBoolean("General.Require Inventory Space")).isTrue();
        assertThat(config.getBoolean("General.Show Commands In Preview")).isTrue();
        assertThat(config.getDouble("General.Roulette Duration Multiplier")).isEqualTo(10.0);
        assertThat(config.getStringList("Hologram.Lines")).containsExactly("{TITLE}", "{LEFT-CLICK}", "{RIGHT-CLICK}");
        assertThat(config.getInt("Particles.Amount")).isEqualTo(25);
        assertThat(config.getString("Particles.Type")).isEqualTo("WITCH");

        assertThat(dataFolder.resolve(".legacy-plugin-data-migrated-v1")).exists();
        try (var backups = Files.list(dataFolder.resolve("legacy-backups"))) {
            Path backup = backups.findFirst().orElseThrow();
            assertThat(backup.resolve("kit.yml")).exists();
            assertThat(backup.resolve("keys.yml")).exists();
        }
        assertThat(migrator.migrate(dataFolder)).isFalse();
        try (var backups = Files.list(dataFolder.resolve("legacy-backups"))) {
            assertThat(backups.count()).isEqualTo(1);
        }
    }

    private void copyFixture(String... files) throws IOException, URISyntaxException {
        for (String file : files) {
            Path source = Path.of(getClass().getResource(FIXTURE + file).toURI());
            Files.copy(source, dataFolder.resolve(file));
        }
    }
}
