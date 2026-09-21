package com.songoda.ultimatekits.key;

import com.songoda.ultimatekits.config.GeneralSettingsView;
import com.songoda.ultimatekits.gui.FakeTexts;
import com.songoda.ultimatekits.gui.LegacyItemText;
import com.songoda.ultimatekits.kit.KitDefinition;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class KeyItemsTest {

    private final GeneralSettingsView settings = mock(GeneralSettingsView.class);
    private final FakeTexts texts = new FakeTexts()
            .with("Items.Key.Name", "<kit> Kit Key")
            .with("Items.Key.Any Name", "Any Kit Key")
            .withList("Items.Key.Lore", List.of("<value> Key", "Left-Click a <kit> crate block"))
            .withList("Items.Key.Any Lore", List.of("<value> Key", "Left-Click any crate block"))
            .with("Items.Key.Gives All", "and receive its contents!")
            .with("Items.Key.Gives Some", "and receive some of its contents!")
            .with("Items.Key.Gives Multiple", "Gives the kit <amount> times.");

    private KeyItems keys;

    @BeforeEach
    void setUp() {
        MockBukkit.mock();
        Plugin plugin = MockBukkit.createMockPlugin();
        when(settings.keyMaterial()).thenReturn(Material.TRIPWIRE_HOOK);
        keys = new KeyItems(plugin, settings, texts, new LegacyItemText());
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void aKeyCarriesItsKitAndDefinitionThroughTheTag() {
        ItemStack key = keys.create(Optional.of(kit("tools")), definition("Regular", 3, 1, false), 4);

        assertThat(key.getType()).isEqualTo(Material.TRIPWIRE_HOOK);
        assertThat(key.getAmount()).isEqualTo(4);
        assertThat(keys.read(key)).contains(new KeyTag(Optional.of("tools"), "Regular"));
    }

    @Test
    void anAnyKeyCarriesNoKit() {
        ItemStack key = keys.create(Optional.empty(), definition("Ultra", 0, 1, true), 1);

        assertThat(keys.read(key)).contains(new KeyTag(Optional.empty(), "Ultra"));
        assertThat(keys.read(key).orElseThrow().opens("anything")).isTrue();
    }

    @Test
    void anItemWithoutTheTagIsNotAKey() {
        assertThat(keys.read(new ItemStack(Material.TRIPWIRE_HOOK))).isEmpty();
        assertThat(keys.read(new ItemStack(Material.STONE))).isEmpty();
        assertThat(keys.read(null)).isEmpty();
    }

    /**
     * Design 7 row 3: only the tag identifies a key, so a key stripped of its name and lore is
     * still a key and an item that merely carries a key's lore is not.
     */
    @Test
    void theLoreIsDecorationAndTheTagIsTheIdentity() {
        ItemStack key = keys.create(Optional.of(kit("tools")), definition("Regular", 3, 1, false), 1);
        ItemStack lookalike = new ItemStack(Material.TRIPWIRE_HOOK);
        new LegacyItemText().lore(lookalike, key.getItemMeta().getLore());
        new LegacyItemText().name(lookalike, key.getItemMeta().getDisplayName());

        assertThat(keys.read(lookalike)).isEmpty();

        new LegacyItemText().lore(key, List.of());
        new LegacyItemText().name(key, "");
        assertThat(keys.read(key)).isPresent();
    }

    @Test
    void aKeyForAllItemsSaysSoAndNamesNoMultiplier() {
        ItemStack key = keys.create(Optional.of(kit("tools")), definition("Ultra", 0, 1, true), 1);

        assertThat(key.getItemMeta().getDisplayName()).isEqualTo("Tools Kit Key");
        assertThat(key.getItemMeta().getLore()).containsExactly(
                "Ultra Key", "Left-Click a Tools crate block", "and receive its contents!");
    }

    @Test
    void aKeyForSomeItemsWithAMultiplierSpellsBothOut() {
        ItemStack key = keys.create(Optional.empty(), definition("Insane", 3, 2, true), 1);

        assertThat(key.getItemMeta().getDisplayName()).isEqualTo("Any Kit Key");
        assertThat(key.getItemMeta().getLore()).containsExactly(
                "Insane Key", "Left-Click any crate block",
                "and receive some of its contents!", "Gives the kit 2 times.");
    }

    /**
     * A key is spent by left-clicking a crate block; the legacy lore said right click, which is
     * the preview. Design 7 row 6: the printed instruction has to match what the click does.
     */
    @Test
    void theLoreTellsThePlayerToLeftClickAndNamesNoKitOnAWildcardKey() {
        List<String> bound = keys.create(Optional.of(kit("tools")), definition("Regular", 3, 1, false), 1)
                .getItemMeta().getLore();
        List<String> wildcard = keys.create(Optional.empty(), definition("Regular", 3, 1, false), 1)
                .getItemMeta().getLore();

        assertThat(bound).contains("Left-Click a Tools crate block").doesNotContain("Right-Click a Tools crate block");
        assertThat(wildcard).contains("Left-Click any crate block");
        assertThat(wildcard).noneMatch(line -> line.contains("a Any") || line.contains("a any"));
    }

    @Test
    void onlyAGlowingDefinitionEnchantsTheItem() {
        assertThat(keys.create(Optional.empty(), definition("Ultra", 0, 1, true), 1)
                .getItemMeta().hasEnchants()).isTrue();
        assertThat(keys.create(Optional.empty(), definition("Regular", 3, 1, false), 1)
                .getItemMeta().hasEnchants()).isFalse();
    }

    private static KitDefinition kit(String key) {
        return new KitDefinition(key);
    }

    private static KeyDefinitionEntry definition(String name, int itemCount, int multiplier, boolean glow) {
        return KeyDefinitionEntry.of(name, itemCount, multiplier, glow);
    }
}
