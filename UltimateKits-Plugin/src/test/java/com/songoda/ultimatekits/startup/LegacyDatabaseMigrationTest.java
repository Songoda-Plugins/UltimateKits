package com.songoda.ultimatekits.startup;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.logging.Logger;

import static org.assertj.core.api.Assertions.assertThat;

class LegacyDatabaseMigrationTest {

    @TempDir
    Path dataFolder;

    @Test
    void importsLegacySqlAndYamlStateWithoutOverwritingOrDuplicatingRows() throws Exception {
        Path fixture = Path.of(getClass().getResource("/legacy-4.10.0-paper-26.1.2/data.yml").toURI());
        Files.copy(fixture, dataFolder.resolve("data.yml"));

        try (Connection connection = DriverManager.getConnection("jdbc:h2:mem:legacy-migration;DB_CLOSE_DELAY=-1")) {
            try (Statement statement = connection.createStatement()) {
                statement.execute("CREATE TABLE ultimatekits_blockdata (type TEXT NOT NULL, kit TEXT NOT NULL, "
                        + "holograms BOOLEAN NOT NULL, displayItems BOOLEAN NOT NULL, particles BOOLEAN NOT NULL, "
                        + "itemOverride BOOLEAN NOT NULL, world TEXT NOT NULL, x INTEGER NOT NULL, y INTEGER NOT NULL, "
                        + "z INTEGER NOT NULL)");
                statement.execute("INSERT INTO ultimatekits_blockdata VALUES "
                        + "('CRATE', 'Tools', TRUE, FALSE, TRUE, TRUE, 'world', 16, 64, -3)");
                statement.execute("CREATE TABLE ultimatekits_kit_blocks (id VARCHAR(200) PRIMARY KEY, "
                        + "world VARCHAR(128) NOT NULL, x INTEGER NOT NULL, y INTEGER NOT NULL, z INTEGER NOT NULL, "
                        + "kit_key VARCHAR(64) NOT NULL, type VARCHAR(32) NOT NULL, hologram BOOLEAN NOT NULL, "
                        + "particles BOOLEAN NOT NULL, display_items BOOLEAN NOT NULL, "
                        + "display_item_override BOOLEAN NOT NULL)");
                statement.execute("CREATE TABLE ultimatekits_cooldowns (id VARCHAR(128) PRIMARY KEY, "
                        + "player_uuid VARCHAR(36) NOT NULL, kit_key VARCHAR(64) NOT NULL, claimed_at BIGINT NOT NULL)");
            }

            LegacyDatabaseMigration migration = new LegacyDatabaseMigration(dataFolder,
                    Logger.getLogger("legacy-database-migration-test"));
            migration.migrate(connection, "ultimatekits_");
            migration.migrate(connection, "ultimatekits_");

            try (Statement statement = connection.createStatement();
                 ResultSet blocks = statement.executeQuery("SELECT kit_key, type, hologram, display_items, "
                         + "display_item_override FROM ultimatekits_kit_blocks")) {
                assertThat(blocks.next()).isTrue();
                assertThat(blocks.getString("kit_key")).isEqualTo("tools");
                assertThat(blocks.getString("type")).isEqualTo("CRATE");
                assertThat(blocks.getBoolean("hologram")).isTrue();
                assertThat(blocks.getBoolean("display_items")).isFalse();
                assertThat(blocks.getBoolean("display_item_override")).isTrue();
                assertThat(blocks.next()).isFalse();
            }
            try (Statement statement = connection.createStatement();
                 ResultSet cooldowns = statement.executeQuery("SELECT player_uuid, kit_key, claimed_at "
                         + "FROM ultimatekits_cooldowns")) {
                assertThat(cooldowns.next()).isTrue();
                assertThat(cooldowns.getString("player_uuid")).isEqualTo("4c1f9d8e-a226-4b15-a8ed-3f81e58f1742");
                assertThat(cooldowns.getString("kit_key")).isEqualTo("tools");
                assertThat(cooldowns.getLong("claimed_at")).isEqualTo(1793132400000L);
                assertThat(cooldowns.next()).isFalse();
            }
        }
    }
}
