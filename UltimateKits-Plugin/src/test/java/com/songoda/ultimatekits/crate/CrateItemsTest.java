package com.songoda.ultimatekits.crate;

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

import static org.assertj.core.api.Assertions.assertThat;

class CrateItemsTest {

    private final FakeTexts texts = new FakeTexts()
            .with("Items.Crate.Name", "<kit> <value> Crate")
            .withList("Items.Crate.Lore", List.of("<value> Crate", "Right-Click to open"))
            .with("Items.Crate.Gives All", "and receive its contents!")
            .with("Items.Crate.Gives Some", "and receive some of its contents!")
            .with("Items.Crate.Gives Multiple", "Gives the kit <amount> times.");

    private CrateItems crates;

    @BeforeEach
    void setUp() {
        MockBukkit.mock();
        Plugin plugin = MockBukkit.createMockPlugin();
        crates = new CrateItems(plugin, texts, new LegacyItemText());
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void aCrateCarriesItsKitAndDefinitionThroughTheTag() {
        ItemStack crate = crates.create(new KitDefinition("tools"), definition("Regular", 3, 1), 2);

        assertThat(crate.getType()).isEqualTo(Material.CHEST);
        assertThat(crate.getAmount()).isEqualTo(2);
        assertThat(crates.read(crate)).contains(new CrateTag("tools", "Regular"));
    }

    @Test
    void anItemWithoutTheTagIsNotACrate() {
        assertThat(crates.read(new ItemStack(Material.CHEST))).isEmpty();
        assertThat(crates.read(null)).isEmpty();
    }

    /**
     * Design 7 row 3: the legacy plugin read the first lore line; a crate is now its tag, so a
     * chest that copies the lore is not one and a crate stripped of its lore still is.
     */
    @Test
    void theLoreIsDecorationAndTheTagIsTheIdentity() {
        ItemStack crate = crates.create(new KitDefinition("tools"), definition("Regular", 3, 1), 1);
        ItemStack lookalike = new ItemStack(Material.CHEST);
        new LegacyItemText().lore(lookalike, crate.getItemMeta().getLore());

        assertThat(crates.read(lookalike)).isEmpty();

        new LegacyItemText().lore(crate, List.of());
        assertThat(crates.read(crate)).isPresent();
    }

    @Test
    void aCrateForAllItemsSaysSoAndNamesNoMultiplier() {
        ItemStack crate = crates.create(new KitDefinition("tools"), definition("Ultra", 0, 1), 1);

        assertThat(crate.getItemMeta().getDisplayName()).isEqualTo("Tools Ultra Crate");
        assertThat(crate.getItemMeta().getLore()).containsExactly(
                "Ultra Crate", "Right-Click to open", "and receive its contents!");
    }

    @Test
    void aCrateForSomeItemsWithAMultiplierSpellsBothOut() {
        ItemStack crate = crates.create(new KitDefinition("tools"), definition("Insane", 3, 2), 1);

        assertThat(crate.getItemMeta().getLore()).containsExactly(
                "Insane Crate", "Right-Click to open",
                "and receive some of its contents!", "Gives the kit 2 times.");
    }

    @Test
    void everyCrateGlows() {
        assertThat(crates.create(new KitDefinition("tools"), definition("Regular", 3, 1), 1)
                .getItemMeta().hasEnchants()).isTrue();
    }

    private static CrateDefinitionEntry definition(String name, int itemCount, int multiplier) {
        return CrateDefinitionEntry.of(name, itemCount, multiplier);
    }
}
