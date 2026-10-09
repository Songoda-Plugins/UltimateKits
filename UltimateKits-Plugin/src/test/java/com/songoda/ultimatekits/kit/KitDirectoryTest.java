package com.songoda.ultimatekits.kit;

import com.songoda.ultimatekits.api.kit.KitItem;
import com.songoda.ultimatekits.api.kit.RewardOptions;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import static org.assertj.core.api.Assertions.assertThat;

class KitDirectoryTest {

    @TempDir
    Path kits;

    private KitDirectory directory;
    private final List<String> logged = new ArrayList<>();
    private Handler handler;
    private Logger logger;

    @BeforeEach
    void setUp() {
        directory = new KitDirectory(kits);
        logger = Logger.getLogger(KitDirectory.class.getName());
        handler = new Handler() {
            @Override
            public void publish(LogRecord record) {
                logged.add(record.getMessage());
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        };
        logger.addHandler(handler);
        logger.setLevel(Level.ALL);
    }

    @AfterEach
    void tearDown() {
        logger.removeHandler(handler);
    }

    /**
     * Mirrors what VInject does: it fills the entry map and the item list reflectively, without the
     * compiler checking either.
     */
    @SuppressWarnings("unchecked")
    private KitEntry entry(String key, List<?> items, boolean withFile) {
        KitEntry entry = KitEntry.forKey(key);
        set(entry, "items", items);
        try {
            ((Map<String, KitEntry>) get(directory, "entries")).put(key, entry);
            if (withFile) {
                Files.writeString(kits.resolve(key + ".yml"), key + ":\n  Delay: 0\n");
            }
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return entry;
    }

    private static void set(Object target, String name, Object value) {
        try {
            Field field = target.getClass().getDeclaredField(name);
            field.setAccessible(true);
            field.set(target, value);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Object get(Object target, String name) {
        try {
            Field field = target.getClass().getDeclaredField(name);
            field.setAccessible(true);
            return field.get(target);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static List<KitItem> oneReward() {
        return List.of(new KitItem.CommandReward("say hi", RewardOptions.defaults()));
    }

    @Test
    void theKitsFolderCountsAsMissingOnlyUntilItExistsEvenWhenEmpty(@TempDir Path dataFolder) throws IOException {
        assertThat(KitDirectory.isMissingIn(dataFolder)).isTrue();

        Files.createDirectory(dataFolder.resolve("kits"));

        assertThat(KitDirectory.isMissingIn(dataFolder)).isFalse();
    }

    @Test
    void aKitWhoseRewardListHoldsANonRewardIsSkippedAndTheOtherKitsStillLoad() throws IOException {
        entry("good", oneReward(), true);
        entry("broken", List.of("Chance: 50"), true);
        entry("alsogood", oneReward(), true);
        byte[] before = Files.readAllBytes(kits.resolve("broken.yml"));

        List<KitDefinition> loaded = directory.load();

        assertThat(loaded).extracting(KitDefinition::key).containsExactly("good", "alsogood");
        assertThat(logged).containsExactly(
                "Skipping kit file 'broken.yml': its rewards could not be read. The file was left untouched.");
        assertThat(Files.readAllBytes(kits.resolve("broken.yml"))).isEqualTo(before);
    }

    /**
     * A kit created and left empty is written with a bare {@code Items:} key, which VInject maps
     * back to a list holding one null. Dropping it is what keeps the kit alive across a restart.
     */
    @Test
    void aKitWhoseItemsKeyWasEmptyLoadsWithoutRewards() {
        entry("empty_items", Arrays.asList((Object) null), true);

        List<KitDefinition> loaded = directory.load();

        assertThat(loaded).extracting(KitDefinition::key).containsExactly("empty_items");
        assertThat(loaded.get(0).items()).isEmpty();
        assertThat(logged).containsExactly("Kit 'empty_items' was loaded without any rewards.");
    }

    @Test
    void aKitWithAnInvalidKeyIsSkipped() {
        entry("Items", oneReward(), false);
        entry("good", oneReward(), true);

        List<KitDefinition> loaded = directory.load();

        assertThat(loaded).extracting(KitDefinition::key).containsExactly("good");
        assertThat(logged).containsExactly(
                "Skipping kit file 'Items.yml': its name is not a valid kit key. The file was left untouched.");
    }

    @Test
    void aFileThatProducedNoEntryIsReportedOnceByName() throws IOException {
        entry("good", oneReward(), true);
        Files.writeString(kits.resolve("mangled.yml"), "mangled:\n  Animation: SPIN\n");

        List<KitDefinition> loaded = directory.load();

        assertThat(loaded).extracting(KitDefinition::key).containsExactly("good");
        assertThat(logged).containsExactly("Kit file 'mangled.yml' produced no kit;"
                + " see the error logged above for the cause. The file was left untouched.");
    }

    @Test
    void aKitWithoutRewardsLoadsButIsReported() {
        entry("empty", List.of(), true);

        assertThat(directory.load()).extracting(KitDefinition::key).containsExactly("empty");
        assertThat(logged).containsExactly("Kit 'empty' was loaded without any rewards.");
    }

    @Test
    void aValidKitLoadsWithoutAnyLogLine() {
        entry("good", oneReward(), true);

        assertThat(directory.load()).hasSize(1);
        assertThat(logged).isEmpty();
    }

    @Test
    void existsCoversLoadedKitsAndFilesThatCouldNotBeRead() throws IOException {
        entry("good", oneReward(), true);
        Files.writeString(kits.resolve("mangled.yml"), "mangled:\n  Animation: SPIN\n");

        assertThat(directory.exists("good")).isTrue();
        assertThat(directory.exists("mangled")).isTrue();
        assertThat(directory.exists("nothing")).isFalse();
    }

    @Test
    void deleteRemovesOnlyThatKitsFile() throws IOException {
        entry("good", oneReward(), true);
        entry("other", oneReward(), true);

        directory.delete("good");

        assertThat(Files.exists(kits.resolve("good.yml"))).isFalse();
        assertThat(Files.exists(kits.resolve("other.yml"))).isTrue();
    }

    /**
     * A hand-named {@code .yaml} file is a kit file too, so it must be found both when a new kit
     * would take its name and when the kit it holds is deleted.
     */
    @Test
    void aYamlFileCountsAsAKitFile() throws IOException {
        entry("good", oneReward(), false);
        Files.writeString(kits.resolve("good.yaml"), "good:\n  Delay: 0\n");
        Files.writeString(kits.resolve("notes.txt"), "not a kit");

        assertThat(directory.exists("good")).isTrue();
        assertThat(directory.exists("notes")).isFalse();

        directory.load();
        assertThat(logged).isEmpty();

        directory.delete("good");
        assertThat(Files.exists(kits.resolve("good.yaml"))).isFalse();
        assertThat(Files.exists(kits.resolve("notes.txt"))).isTrue();
    }

    @Test
    void deletingAnUnknownKitLeavesEveryFileAlone() {
        entry("good", oneReward(), true);

        directory.delete("nothing");

        assertThat(Files.exists(kits.resolve("good.yml"))).isTrue();
    }
}
