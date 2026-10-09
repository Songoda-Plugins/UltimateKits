package com.songoda.ultimatekits.kit;

import com.songoda.core.SongodaPlugin;
import com.songoda.core.vinject.annotation.RegisterReloadHook;
import com.songoda.ultimatekits.api.kit.KitItem;
import net.vortexdevelopment.vinject.annotation.yaml.YamlCollection;
import net.vortexdevelopment.vinject.annotation.yaml.YamlDirectory;
import net.vortexdevelopment.vinject.di.ConfigurationContainer;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Stream;

@RegisterReloadHook
@YamlDirectory(dir = KitDirectory.DIRECTORY, target = KitEntry.class)
public final class KitDirectory {

    static final String DIRECTORY = "kits";

    private static final String EXTENSION = ".yml";
    private static final String ALTERNATE_EXTENSION = ".yaml";
    private static final Logger LOGGER = Logger.getLogger(KitDirectory.class.getName());

    @YamlCollection(DIRECTORY)
    private final Map<String, KitEntry> entries = new LinkedHashMap<>();

    private final Path directory;

    public KitDirectory() {
        this(null);
    }

    KitDirectory(Path directory) {
        this.directory = directory;
    }

    public static boolean isMissingIn(Path dataFolder) {
        return Files.notExists(dataFolder.resolve(DIRECTORY));
    }

    /**
     * Entries that fail validation stay in the map on purpose: nothing hands them out as a kit, so
     * nothing ever writes them back over a file the plugin could not read.
     */
    public List<KitDefinition> load() {
        List<KitDefinition> kits = new ArrayList<>();
        for (KitEntry entry : List.copyOf(entries.values())) {
            String key = entry.key();
            if (!KitNames.isValidKey(key)) {
                warn(key, "its name is not a valid kit key");
                continue;
            }
            if (!hasOnlyRewards(entry)) {
                warn(key, "its rewards could not be read");
                continue;
            }
            KitDefinition kit = entry.toDefinition();
            if (kit.items().isEmpty()) {
                LOGGER.warning(() -> "Kit '" + key + "' was loaded without any rewards.");
            }
            kits.add(kit);
        }
        reportFilesWithoutEntry();
        return kits;
    }

    /**
     * True when the key is taken by a loaded kit or by a file the plugin could not read, so a new
     * kit is never created on top of a file an admin still has to fix.
     */
    public boolean exists(String key) {
        return entries.containsKey(key) || fileFor(key).isPresent();
    }

    public void save(KitDefinition kit) {
        KitEntry existing = entries.get(kit.key());
        KitEntry entry = existing == null ? KitEntry.forKey(kit.key()) : existing;
        entry.apply(kit);
        if (existing == null) {
            ConfigurationContainer.getInstance().registerAndSaveItemObject(KitDirectory.class, kit.key(), entry);
            return;
        }
        ConfigurationContainer.getInstance().saveItemObject(entry);
    }

    public void delete(String key) {
        if (entries.remove(key) == null) {
            return;
        }
        fileFor(key).ifPresent(file -> {
            try {
                Files.delete(file);
            } catch (IOException e) {
                LOGGER.log(Level.WARNING, e, () -> "Could not delete " + file);
            }
        });
    }

    /**
     * VInject catches a mapping failure per file and only prints a stack trace, so a file that
     * produced no entry at all would otherwise be reported to the admin by nobody.
     */
    private void reportFilesWithoutEntry() {
        Path dir = directory();
        if (dir == null || !Files.isDirectory(dir)) {
            return;
        }
        try (Stream<Path> files = Files.list(dir)) {
            files.map(path -> path.getFileName().toString())
                    .filter(KitDirectory::isKitFile)
                    .filter(name -> !entries.containsKey(keyOf(name)))
                    .forEach(name -> LOGGER.warning(() -> "Kit file '" + name
                            + "' produced no kit; see the error logged above for the cause."
                            + " The file was left untouched."));
        } catch (IOException e) {
            LOGGER.log(Level.WARNING, e, () -> "Could not list " + dir);
        }
    }

    private Optional<Path> fileFor(String key) {
        Path dir = directory();
        if (dir == null) {
            return Optional.empty();
        }
        return Stream.of(dir.resolve(key + EXTENSION), dir.resolve(key + ALTERNATE_EXTENSION))
                .filter(Files::exists)
                .findFirst();
    }

    private Path directory() {
        if (directory != null) {
            return directory;
        }
        SongodaPlugin plugin = SongodaPlugin.getInstance();
        return plugin == null ? null : plugin.getDataFolder().toPath().resolve(DIRECTORY);
    }

    /**
     * Iterated as a raw list: a typed stream would make the compiler insert a cast that throws on
     * exactly the polluted element this guard exists to find.
     */
    private static boolean hasOnlyRewards(KitEntry entry) {
        List<?> items = entry.items();
        if (items == null) {
            return false;
        }
        for (Object item : items) {
            if (item != null && !(item instanceof KitItem)) {
                return false;
            }
        }
        return true;
    }

    private static boolean isKitFile(String name) {
        return name.endsWith(EXTENSION) || name.endsWith(ALTERNATE_EXTENSION);
    }

    private static String keyOf(String fileName) {
        return fileName.substring(0, fileName.lastIndexOf('.'));
    }

    private void warn(String key, String cause) {
        LOGGER.warning(() -> "Skipping kit file '" + key + EXTENSION + "': " + cause
                + ". The file was left untouched.");
    }
}
