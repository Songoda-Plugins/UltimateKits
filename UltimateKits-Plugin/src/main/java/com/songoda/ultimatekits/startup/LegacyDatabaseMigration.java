package com.songoda.ultimatekits.startup;

import com.songoda.core.database.DataMigration;
import com.songoda.ultimatekits.kit.KitNames;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Logger;

/** Copies legacy cooldown and kit-block state into the current repository tables without deleting it. */
public final class LegacyDatabaseMigration extends DataMigration {

    private final Path dataFolder;
    private final Logger logger;

    public LegacyDatabaseMigration(Path dataFolder, Logger logger) {
        super(3);
        this.dataFolder = dataFolder;
        this.logger = logger;
    }

    @Override
    public void migrate(Connection connection, String tablePrefix) throws SQLException {
        migrateBlockTable(connection, tablePrefix);
        migrateDataYaml(connection, tablePrefix);
    }

    private void migrateBlockTable(Connection connection, String prefix) throws SQLException {
        String oldTable = prefix + "blockdata";
        if (!tableExists(connection.getMetaData(), oldTable)) {
            return;
        }
        String destination = prefix + "kit_blocks";
        String existsSql = "SELECT 1 FROM " + destination + " WHERE world = ? AND x = ? AND y = ? AND z = ?";
        String insertSql = "INSERT INTO " + destination + " (id, world, x, y, z, kit_key, type, hologram, particles, "
                + "display_items, display_item_override) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        Set<String> seen = new HashSet<>();
        int migrated = 0;
        int skipped = 0;
        try (PreparedStatement source = connection.prepareStatement("SELECT type, kit, holograms, displayItems, particles, "
                + "itemOverride, world, x, y, z FROM " + oldTable);
             ResultSet rows = source.executeQuery();
             PreparedStatement exists = connection.prepareStatement(existsSql);
             PreparedStatement insert = connection.prepareStatement(insertSql)) {
            while (rows.next()) {
                String world = rows.getString("world");
                int x = rows.getInt("x");
                int y = rows.getInt("y");
                int z = rows.getInt("z");
                String positionKey = world + ":" + x + ":" + y + ":" + z;
                if (!seen.add(positionKey) || existsAt(exists, world, x, y, z)) {
                    skipped++;
                    continue;
                }
                String kitKey = KitNames.normalizeKey(rows.getString("kit"));
                String type = rows.getString("type");
                if (type == null || !Set.of("PREVIEW", "CRATE", "CLAIM").contains(type.toUpperCase(Locale.ROOT))) {
                    throw new SQLException("Legacy kit block at " + positionKey + " has unknown type " + type);
                }
                insert.setString(1, x + ":" + y + ":" + z + ":" + world);
                insert.setString(2, world);
                insert.setInt(3, x);
                insert.setInt(4, y);
                insert.setInt(5, z);
                insert.setString(6, kitKey);
                insert.setString(7, type.toUpperCase(Locale.ROOT));
                insert.setBoolean(8, rows.getBoolean("holograms"));
                insert.setBoolean(9, rows.getBoolean("particles"));
                insert.setBoolean(10, rows.getBoolean("displayItems"));
                insert.setBoolean(11, rows.getBoolean("itemOverride"));
                insert.executeUpdate();
                migrated++;
            }
        }
        logger.info("Imported " + migrated + " legacy kit-block rows; kept " + skipped
                + " duplicate or already-current positions and retained the source table.");
    }

    private void migrateDataYaml(Connection connection, String prefix) throws SQLException {
        Path legacyData = dataFolder.resolve("data.yml");
        if (!Files.exists(legacyData)) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(legacyData.toFile());
        migrateCooldowns(connection, prefix + "cooldowns", yaml);
        migrateYamlBlocks(connection, prefix + "kit_blocks", yaml);
    }

    private void migrateCooldowns(Connection connection, String table, YamlConfiguration yaml) throws SQLException {
        ConfigurationSection kits = yaml.getConfigurationSection("Kits");
        if (kits == null) {
            return;
        }
        String existsSql = "SELECT 1 FROM " + table + " WHERE player_uuid = ? AND kit_key = ?";
        String insertSql = "INSERT INTO " + table + " (id, player_uuid, kit_key, claimed_at) VALUES (?, ?, ?, ?)";
        int migrated = 0;
        try (PreparedStatement exists = connection.prepareStatement(existsSql);
             PreparedStatement insert = connection.prepareStatement(insertSql)) {
            for (String oldKitKey : kits.getKeys(false)) {
                ConfigurationSection delays = kits.getConfigurationSection(oldKitKey + ".delays");
                if (delays == null) {
                    continue;
                }
                String kitKey = KitNames.normalizeKey(oldKitKey);
                for (String oldUuid : delays.getKeys(false)) {
                    UUID playerId;
                    try {
                        playerId = UUID.fromString(oldUuid);
                    } catch (IllegalArgumentException e) {
                        throw new SQLException("Legacy cooldown for kit " + oldKitKey
                                + " has an invalid player UUID " + oldUuid, e);
                    }
                    if (existsAt(exists, playerId.toString(), kitKey)) {
                        continue;
                    }
                    long claimedAt = delays.getLong(oldUuid);
                    insert.setString(1, playerId + ":" + kitKey);
                    insert.setString(2, playerId.toString());
                    insert.setString(3, kitKey);
                    insert.setLong(4, claimedAt);
                    insert.executeUpdate();
                    migrated++;
                }
            }
        }
        logger.info("Imported " + migrated + " legacy cooldown rows from data.yml.");
    }

    private void migrateYamlBlocks(Connection connection, String table, YamlConfiguration yaml) throws SQLException {
        ConfigurationSection blocks = yaml.getConfigurationSection("BlockData");
        if (blocks == null) {
            return;
        }
        String existsSql = "SELECT 1 FROM " + table + " WHERE world = ? AND x = ? AND y = ? AND z = ?";
        String insertSql = "INSERT INTO " + table + " (id, world, x, y, z, kit_key, type, hologram, particles, "
                + "display_items, display_item_override) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        int migrated = 0;
        try (PreparedStatement exists = connection.prepareStatement(existsSql);
             PreparedStatement insert = connection.prepareStatement(insertSql)) {
            for (String locationKey : blocks.getKeys(false)) {
                LegacyLocation location = parseLocation(locationKey);
                String root = "BlockData." + locationKey;
                String kitKey = KitNames.normalizeKey(yaml.getString(root + ".kit", ""));
                String type = yaml.getString(root + ".type", "PREVIEW").toUpperCase(Locale.ROOT);
                if (!Set.of("PREVIEW", "CRATE", "CLAIM").contains(type)) {
                    throw new SQLException("Legacy kit block at " + locationKey + " has unknown type " + type);
                }
                if (existsAt(exists, location.world(), location.x(), location.y(), location.z())) {
                    continue;
                }
                insert.setString(1, location.x() + ":" + location.y() + ":" + location.z() + ":" + location.world());
                insert.setString(2, location.world());
                insert.setInt(3, location.x());
                insert.setInt(4, location.y());
                insert.setInt(5, location.z());
                insert.setString(6, kitKey);
                insert.setString(7, type);
                insert.setBoolean(8, yaml.getBoolean(root + ".holograms", false));
                insert.setBoolean(9, yaml.getBoolean(root + ".particles", false));
                insert.setBoolean(10, yaml.getBoolean(root + ".displayItems", false));
                insert.setBoolean(11, yaml.getBoolean(root + ".itemOverride", false));
                insert.executeUpdate();
                migrated++;
            }
        }
        logger.info("Imported " + migrated + " legacy YAML kit-block rows from data.yml.");
    }

    private static LegacyLocation parseLocation(String serialized) throws SQLException {
        String[] values = serialized.split(":");
        try {
            if (values.length == 7 && values[1].equalsIgnoreCase("x")
                    && values[3].equalsIgnoreCase("y") && values[5].equalsIgnoreCase("z")) {
                return new LegacyLocation(values[0], floorCoordinate(values[2]), floorCoordinate(values[4]),
                        floorCoordinate(values[6]));
            }
            if (values.length == 4) {
                return new LegacyLocation(values[0], floorCoordinate(values[1]), floorCoordinate(values[2]),
                        floorCoordinate(values[3]));
            }
        } catch (NumberFormatException e) {
            throw new SQLException("Could not parse coordinates in legacy kit-block location key " + serialized, e);
        }
        throw new SQLException("Could not parse legacy kit-block location key " + serialized);
    }

    private static int floorCoordinate(String value) {
        return (int) Math.floor(Double.parseDouble(value));
    }

    private static boolean tableExists(DatabaseMetaData metadata, String name) throws SQLException {
        try (ResultSet tables = metadata.getTables(null, null, "%", new String[]{"TABLE"})) {
            while (tables.next()) {
                if (name.equalsIgnoreCase(tables.getString("TABLE_NAME"))) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean existsAt(PreparedStatement query, String world, int x, int y, int z) throws SQLException {
        query.setString(1, world);
        query.setInt(2, x);
        query.setInt(3, y);
        query.setInt(4, z);
        try (ResultSet result = query.executeQuery()) {
            return result.next();
        }
    }

    private static boolean existsAt(PreparedStatement query, String playerUuid, String kitKey) throws SQLException {
        query.setString(1, playerUuid);
        query.setString(2, kitKey);
        try (ResultSet result = query.executeQuery()) {
            return result.next();
        }
    }

    private record LegacyLocation(String world, int x, int y, int z) {
    }
}
