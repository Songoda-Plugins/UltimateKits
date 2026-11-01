package com.songoda.ultimatekits.startup;

import com.songoda.ultimatekits.kit.KitNames;
import de.tr7zw.changeme.nbtapi.NBT;
import de.tr7zw.changeme.nbtapi.NBTItem;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Logger;

/** Converts the 4.x plugin files into the current per-kit and typed-config formats. */
public final class LegacyPluginDataMigrator {

    private static final String MARKER = ".legacy-plugin-data-migrated-v1";
    private static final DateTimeFormatter BACKUP_TIME = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS");

    private final Logger logger;

    public LegacyPluginDataMigrator(Logger logger) {
        this.logger = logger;
    }

    public boolean migrate(Path dataFolder) {
        Path marker = dataFolder.resolve(MARKER);
        if (Files.exists(marker)) {
            return false;
        }

        Path oldKits = dataFolder.resolve("kit.yml");
        Path oldCategories = dataFolder.resolve("category.yml");
        Path oldKeys = dataFolder.resolve("keys.yml");
        Path oldCrates = dataFolder.resolve("crates.yml");
        Path config = dataFolder.resolve("config.yml");
        Path data = dataFolder.resolve("data.yml");
        YamlConfiguration kitYaml = load(oldKits);
        boolean hasKits = kitYaml.isConfigurationSection("Kits");
        boolean hasOldSettings = hasLegacySettings(load(config)) || hasLegacyParticleSettings(load(config))
                || hasLegacyParticleSettings(load(data));
        boolean hasOldDefinitions = hasLegacyDefinitionFields(load(oldKeys), "Keys")
                || hasLegacyDefinitionFields(load(oldCrates), "Crates");

        if (!hasKits && !Files.exists(oldCategories) && !hasOldSettings && !hasOldDefinitions) {
            return false;
        }

        backup(dataFolder, List.of(oldKits, oldCategories, oldKeys, oldCrates, config, data,
                dataFolder.resolve("ultimatekits.mv.db"), dataFolder.resolve("ultimatekits.trace.db")));

        if (hasKits) {
            String currencySymbol = load(config).getString("Main.Currency Symbol", "$");
            migrateKits(dataFolder, kitYaml, currencySymbol);
        }
        if (Files.exists(oldCategories)) {
            migrateCategories(dataFolder, load(oldCategories));
        }
        if (hasOldDefinitions) {
            migrateDefinitions(oldKeys, "Keys", "Item Amount", "Amount of kit received", "Enchanted");
            migrateDefinitions(oldCrates, "Crates", "Item Amount", "Amount of kit received", null);
        }
        if (hasOldSettings) {
            migrateSettings(config, load(config), load(data));
        }

        try {
            Files.writeString(marker, "Migrated legacy UltimateKits plugin data.\n");
        } catch (IOException e) {
            throw new IllegalStateException("Could not record completion of the legacy data conversion", e);
        }
        logger.info("Converted legacy UltimateKits files; the untouched source files are backed up under legacy-backups.");
        return hasKits;
    }

    private void migrateKits(Path dataFolder, YamlConfiguration legacy, String currencySymbol) {
        ConfigurationSection section = legacy.getConfigurationSection("Kits");
        Map<String, String> sourceNames = new LinkedHashMap<>();
        for (String oldKey : section.getKeys(false)) {
            String key = KitNames.normalizeKey(oldKey);
            if (!KitNames.isValidKey(key)) {
                throw new IllegalStateException("Legacy kit '" + oldKey + "' cannot be converted to a valid current kit key");
            }
            String previous = sourceNames.putIfAbsent(key, oldKey);
            if (previous != null) {
                throw new IllegalStateException("Legacy kits '" + previous + "' and '" + oldKey
                        + "' normalize to the same current kit key '" + key + "'");
            }
        }

        Path directory = dataFolder.resolve("kits");
        try {
            Files.createDirectories(directory);
        } catch (IOException e) {
            throw new IllegalStateException("Could not create the current kits directory", e);
        }

        int order = 0;
        for (Map.Entry<String, String> kitName : sourceNames.entrySet()) {
            String key = kitName.getKey();
            String oldPath = "Kits." + kitName.getValue();
            Path destination = directory.resolve(key + ".yml");
            if (Files.exists(destination)) {
                logger.warning("Kept existing current kit file " + destination.getFileName()
                        + "; the legacy kit is preserved in the backup.");
                order++;
                continue;
            }

            YamlConfiguration converted = new YamlConfiguration();
            copyString(legacy, oldPath + ".title", converted, "Title");
            converted.set("Delay", legacy.getLong(oldPath + ".delay", 0L));
            if (legacy.contains(oldPath + ".price")) {
                converted.set("Price", legacy.getDouble(oldPath + ".price"));
            } else {
                copyString(legacy, oldPath + ".link", converted, "Link");
            }
            converted.set("Hidden", legacy.getBoolean(oldPath + ".hidden", false));
            copyString(legacy, oldPath + ".category", converted, "Category");
            converted.set("Animation", legacy.getString(oldPath + ".animation", "NONE"));
            converted.set("Order", order++);

            String displayItem = legacy.getString(oldPath + ".displayItem");
            if (displayItem != null && !displayItem.isBlank()) {
                converted.set("Display Item", serializeIcon(readItem(displayItem, oldPath + ".displayItem")));
            }

            List<?> oldItems = legacy.getList(oldPath + ".items", List.of());
            List<Map<String, Object>> items = new ArrayList<>(oldItems.size());
            for (int index = 0; index < oldItems.size(); index++) {
                items.add(convertReward(oldItems.get(index).toString(), oldPath + ".items[" + index + "]",
                        currencySymbol));
            }
            converted.set("Items", items);
            saveNewFile(converted, destination);
        }
    }

    private Map<String, Object> convertReward(String source, String context, String currencySymbol) {
        String value = source;
        double chance = 0;
        String displayMaterial = null;
        String displayName = null;
        String displayLore = null;
        if (!source.startsWith("{") && source.contains(";")) {
            String[] split = source.split(";", 2);
            value = split[1];
            for (String token : split[0].replace(String.valueOf((char) 167), "").split("~")) {
                String[] option = token.split(":", 2);
                if (option.length != 2) {
                    continue;
                }
                switch (option[0].trim().toLowerCase(Locale.ROOT)) {
                    case "chance" -> chance = Double.parseDouble(option[1].trim());
                    case "display-item" -> displayMaterial = option[1].trim();
                    case "display-name" -> displayName = option[1].trim();
                    case "display-lore" -> displayLore = option[1].trim();
                    default -> logger.warning("Unknown legacy reward option '" + option[0]
                            + "' in " + context + "; source file retained in backup.");
                }
            }
        }

        Map<String, Object> converted = new LinkedHashMap<>();
        if (value.startsWith("/")) {
            converted.put("Command", value.substring(1));
        } else if (currencySymbol != null && !currencySymbol.isEmpty() && value.startsWith(currencySymbol)
                && value.length() > currencySymbol.length()) {
            converted.put("Money", value.substring(currencySymbol.length()).trim());
        } else {
            ItemStack item = readItem(value, context);
            NBTItem tagged = new NBTItem(item);
            if (tagged.hasTag("chance")) {
                chance = tagged.getDouble("chance");
            }
            if (tagged.hasTag("display-item")) {
                displayMaterial = tagged.getString("display-item");
            }
            if (tagged.hasTag("display-name")) {
                displayName = tagged.getString("display-name");
            }
            if (tagged.hasTag("display-lore")) {
                displayLore = tagged.getString("display-lore");
            }
            converted.put("Item", Base64.getEncoder().encodeToString(item.serializeAsBytes()));
        }

        if (chance > 0 && chance < 100) {
            int normalized = (int) Math.round(chance);
            if (normalized != chance) {
                logger.warning("Rounded legacy fractional reward chance " + chance + " to " + normalized
                        + " in " + context + "; the original is retained in the legacy backup.");
            }
            converted.put("Chance", normalized);
        }
        if (displayMaterial != null) {
            Material material = Material.matchMaterial(displayMaterial);
            if (material == null) {
                throw new IllegalStateException("Unknown legacy reward display material '" + displayMaterial
                        + "' in " + context);
            }
            converted.put("Display Item", serializeIcon(new ItemStack(material)));
        }
        if (displayName != null) {
            converted.put("Display Name", toMiniMessage(displayName));
        }
        if (displayLore != null) {
            converted.put("Display Lore", toMiniMessage(displayLore));
        }
        return converted;
    }

    private ItemStack readItem(String snbt, String context) {
        try {
            ItemStack item = NBT.itemStackFromNBT(NBT.parseNBT(snbt));
            if (item == null || item.getType().isAir()) {
                throw new IllegalArgumentException("Legacy item resolved to air");
            }
            return item;
        } catch (RuntimeException e) {
            throw new IllegalStateException("Could not deserialize the legacy item at " + context
                    + "; the plugin data backup was created and the original was left untouched", e);
        }
    }

    private void migrateCategories(Path dataFolder, YamlConfiguration legacy) {
        ConfigurationSection source = legacy.getConfigurationSection("Categories");
        if (source == null) {
            return;
        }
        Path destination = dataFolder.resolve("categories.yml");
        YamlConfiguration converted = Files.exists(destination) ? load(destination) : new YamlConfiguration();
        ConfigurationSection existing = converted.getConfigurationSection("Categories");
        for (String key : source.getKeys(false)) {
            String target = "Categories." + key;
            if (existing != null && existing.contains(key)) {
                continue;
            }
            String displayName = legacy.getString("Categories." + key + ".name");
            if (displayName != null) {
                converted.set(target + ".Display Name", toMiniMessage(displayName));
            }
            String materialName = legacy.getString("Categories." + key + ".material");
            if (materialName != null) {
                Material material = Material.matchMaterial(materialName);
                if (material == null) {
                    throw new IllegalStateException("Unknown legacy category material '" + materialName
                            + "' for category '" + key + "'");
                }
                converted.set(target + ".Icon", serializeIcon(new ItemStack(material)));
            }
        }
        saveNewFile(converted, destination);
    }

    private void migrateDefinitions(Path path, String root, String itemCountKey, String multiplierKey,
                                    @Nullable String glowKey) {
        if (!Files.exists(path)) {
            return;
        }
        YamlConfiguration legacy = load(path);
        ConfigurationSection definitions = legacy.getConfigurationSection(root);
        if (definitions == null) {
            return;
        }
        boolean isLegacy = definitions.getKeys(false).stream().anyMatch(name ->
                definitions.contains(name + "." + itemCountKey) || definitions.contains(name + "." + multiplierKey));
        if (!isLegacy) {
            return;
        }

        YamlConfiguration converted = new YamlConfiguration();
        for (String name : definitions.getKeys(false)) {
            String old = root + "." + name;
            String target = root + "." + name;
            int itemCount = legacy.getInt(old + "." + itemCountKey, 0);
            converted.set(target + ".Item Count", itemCount < 0 ? 0 : itemCount);
            converted.set(target + ".Kit Multiplier", Math.max(1, legacy.getInt(old + "." + multiplierKey, 1)));
            if (glowKey != null) {
                converted.set(target + ".Glow", legacy.getBoolean(old + "." + glowKey, false));
            }
            List<?> rawOverrides = legacy.getList(old + ".Amount overrides", List.of());
            for (Object raw : rawOverrides) {
                String[] pair = raw.toString().split(":", 2);
                if (pair.length != 2) {
                    logger.warning("Ignored malformed legacy amount override '" + raw + "' for " + name
                            + "; the original is retained in the legacy backup.");
                    continue;
                }
                converted.set(target + ".Amount Overrides." + KitNames.normalizeKey(pair[0]),
                        Integer.parseInt(pair[1].trim()));
            }
        }
        saveNewFile(converted, path);
    }

    private void migrateSettings(Path path, YamlConfiguration legacy, YamlConfiguration data) {
        YamlConfiguration converted = Files.exists(path) ? load(path) : new YamlConfiguration();
        if (legacy.isConfigurationSection("Main")) {
            copyBoolean(legacy, "Main.Prevent The Redeeming of a Kit When Inventory Is Full", converted,
                    "General.Require Inventory Space");
            copyBoolean(legacy, "Main.Automatically Equip Armor Given From a Kit", converted,
                    "General.Auto Equip Armor");
            copyBoolean(legacy, "Main.Sounds Enabled", converted, "General.Play Sound On Claim");
            copyBoolean(legacy, "Main.Display Chance In Preview", converted, "General.Show Chance In Preview");
            copyBooleanInverted(legacy, "Main.Dont Preview Commands In Kits", converted,
                    "General.Show Commands In Preview");
            copyString(legacy, "Main.Currency Symbol", converted, "General.Currency Symbol");
            copyString(legacy, "Main.Starter Kit", converted, "General.Starter Kit");
            copyString(legacy, "Main.Key Material", converted, "General.Key Material");
            if (legacy.contains("Main.Roulette Length Multiplier")) {
                converted.set("General.Roulette Duration Multiplier",
                        legacy.getDouble("Main.Roulette Length Multiplier"));
            }
            List<String> hologram = legacy.getStringList("Main.Hologram Layout");
            if (!hologram.isEmpty()) {
                converted.set("Hologram.Lines", hologram);
            }
        }
        copyString(legacy, "Interfaces.Exit Icon", converted, "Interface.Exit Button");
        copyString(legacy, "Interfaces.Buy Icon", converted, "Interface.Buy Button");
        copyString(legacy, "Interfaces.Glass Type 1", converted, "Interface.Glass Background");
        copyString(legacy, "Interfaces.Glass Type 2", converted, "Interface.Glass Corner");
        copyString(legacy, "Interfaces.Glass Type 3", converted, "Interface.Glass Edge");
        copyBoolean(legacy, "Interfaces.Replace Glass Type 1 With Rainbow Glass", converted,
                "Interface.Rainbow Glass");
        copyBoolean(legacy, "Interfaces.Do Not Use Glass Borders", converted, "Interface.No Borders");

        YamlConfiguration particleSource = hasLegacyParticleSettings(legacy) ? legacy : data;
        String amountPath = particleSource.contains("data.particlesettings.amount")
                ? "data.particlesettings.amount" : "data.particlesettings.ammount";
        if (particleSource.contains(amountPath)) {
            converted.set("Particles.Amount", particleSource.getInt(amountPath));
        }
        String legacyParticle = particleSource.getString("data.particlesettings.type");
        if (legacyParticle != null) {
            converted.set("Particles.Type", migrateParticleName(legacyParticle));
        }
        saveNewFile(converted, path);
    }

    private String migrateParticleName(String legacyName) {
        String normalized = legacyName.trim().toUpperCase(Locale.ROOT);
        if (normalized.equals("SPELL_WITCH")) {
            normalized = "WITCH";
        }
        try {
            return Particle.valueOf(normalized).name();
        } catch (IllegalArgumentException e) {
            logger.warning("Legacy particle type '" + legacyName + "' is not supported by this server; using WITCH.");
            return "WITCH";
        }
    }

    private static Map<String, Object> serializeIcon(ItemStack item) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("Material", item.getType().name());
        result.put("Amount", item.getAmount());
        return result;
    }

    private static String toMiniMessage(String text) {
        LegacyComponentSerializer serializer = text.indexOf('§') >= 0
                ? LegacyComponentSerializer.legacySection() : LegacyComponentSerializer.legacyAmpersand();
        return MiniMessage.miniMessage().serialize(serializer.deserialize(text));
    }

    private static boolean hasLegacySettings(YamlConfiguration config) {
        return config.isConfigurationSection("Main") || config.isConfigurationSection("Interfaces");
    }

    private static boolean hasLegacyParticleSettings(YamlConfiguration config) {
        return config.contains("data.particlesettings.amount") || config.contains("data.particlesettings.ammount")
                || config.contains("data.particlesettings.type");
    }

    private static boolean hasLegacyDefinitionFields(YamlConfiguration config, String root) {
        ConfigurationSection definitions = config.getConfigurationSection(root);
        return definitions != null && definitions.getKeys(false).stream().anyMatch(name ->
                definitions.contains(name + ".Item Amount") || definitions.contains(name + ".Amount of kit received"));
    }

    private static void copyString(YamlConfiguration source, String from, YamlConfiguration target, String to) {
        if (source.contains(from) && !target.contains(to)) {
            target.set(to, source.get(from));
        }
    }

    private static void copyBoolean(YamlConfiguration source, String from, YamlConfiguration target, String to) {
        if (source.contains(from) && !target.contains(to)) {
            target.set(to, source.getBoolean(from));
        }
    }

    private static void copyBooleanInverted(YamlConfiguration source, String from, YamlConfiguration target,
                                             String to) {
        if (source.contains(from) && !target.contains(to)) {
            target.set(to, !source.getBoolean(from));
        }
    }

    private static YamlConfiguration load(Path path) {
        return Files.exists(path) ? YamlConfiguration.loadConfiguration(path.toFile()) : new YamlConfiguration();
    }

    private static void saveNewFile(YamlConfiguration configuration, Path destination) {
        try {
            Files.createDirectories(destination.getParent());
            Path temporary = destination.resolveSibling(destination.getFileName() + ".migration-tmp");
            configuration.save(temporary.toFile());
            try {
                Files.move(temporary, destination, StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException unsupportedAtomicMove) {
                Files.move(temporary, destination, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            throw new IllegalStateException("Could not write converted plugin file " + destination.getFileName(), e);
        }
    }

    private void backup(Path dataFolder, List<Path> sources) {
        List<Path> present = sources.stream().filter(Files::exists).toList();
        if (present.isEmpty()) {
            return;
        }
        Path backup = dataFolder.resolve("legacy-backups").resolve(BACKUP_TIME.format(LocalDateTime.now()));
        try {
            Files.createDirectories(backup);
            for (Path source : present) {
                Files.copy(source, backup.resolve(source.getFileName()), StandardCopyOption.COPY_ATTRIBUTES);
            }
            logger.info("Created a recoverable legacy data backup at " + backup.toAbsolutePath());
        } catch (IOException e) {
            throw new IllegalStateException("Could not back up legacy UltimateKits data before conversion", e);
        }
    }
}
