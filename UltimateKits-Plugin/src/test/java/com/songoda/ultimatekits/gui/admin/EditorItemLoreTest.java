package com.songoda.ultimatekits.gui.admin;

import com.songoda.ultimatekits.api.kit.KitItem;
import com.songoda.ultimatekits.api.kit.RewardOptions;
import com.songoda.ultimatekits.economy.Economy;
import com.songoda.ultimatekits.gui.FakeTexts;
import com.songoda.ultimatekits.gui.LegacyItemText;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class EditorItemLoreTest {

    private final Economy economy = mock(Economy.class);
    private final FakeTexts texts = new FakeTexts()
            .with("Gui.Editor.Item Separator", "----")
            .with("Gui.Editor.Item Chance", "Chance: <value>%")
            .with("Gui.Editor.Item Display Item", "Display Item: <value>")
            .with("Gui.Editor.Item Display Name", "Display Name: <value>")
            .with("Gui.Editor.Item Display Lore", "Display Lore: <value>")
            .with("Gui.Editor.Unset", "Not set")
            .withList("Gui.Editor.Item Function Lore", List.of("Shift-Left-Click to raise the chance."))
            .with("Gui.Preview.Command Item Name", "Command reward")
            .with("Gui.Preview.Money Item Name", "<amount>")
            .with("Gui.Editor.Command Lore", "<value>");

    private EditorItemLore lore;

    @BeforeEach
    void setUp() {
        MockBukkit.mock();
        Plugin plugin = MockBukkit.createMockPlugin();
        when(economy.format(any())).thenAnswer(invocation -> "$" + invocation.getArgument(0));
        lore = new EditorItemLore(plugin, economy, texts, new LegacyItemText());
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void moveModeShowsTheRewardsOwnStackSoTheAdminGetsItBackUnchanged() {
        ItemStack sword = namedSword();

        ItemStack shown = lore.decorate(new KitItem.ItemReward(sword, RewardOptions.defaults()), false);

        assertThat(shown).isEqualTo(sword);
        assertThat(shown).isNotSameAs(sword);
    }

    @Test
    void functionModeAddsTheChanceAndTheHelpLines() {
        RewardOptions options = new RewardOptions(35, Optional.of(new ItemStack(Material.BEACON)),
                Optional.of("Shiny"), Optional.empty());

        ItemStack shown = lore.decorate(new KitItem.ItemReward(namedSword(), options), true);

        assertThat(shown.getItemMeta().getLore()).containsExactly(
                "----",
                "Chance: 35%",
                "Display Item: BEACON",
                "Display Name: Shiny",
                "Display Lore: Not set",
                "Shift-Left-Click to raise the chance.");
    }

    @Test
    void aRewardThatIsAlwaysGivenIsShownAsAHundredPercent() {
        ItemStack shown = lore.decorate(new KitItem.ItemReward(namedSword(), RewardOptions.defaults()), true);

        assertThat(shown.getItemMeta().getLore()).contains("Chance: 100%");
    }

    @Test
    void aCommandMarkerCarriesItsCommandThroughThePersistentData() {
        ItemStack marker = lore.commandMarker("give {player} diamond 1");

        assertThat(marker.getType()).isEqualTo(Material.PAPER);
        assertThat(lore.fromMarker(marker))
                .contains(new KitItem.CommandReward("give {player} diamond 1", RewardOptions.defaults()));
    }

    @Test
    void aMoneyMarkerCarriesItsAmountThroughThePersistentData() {
        ItemStack marker = lore.moneyMarker(new BigDecimal("250.50"));

        assertThat(marker.getItemMeta().getDisplayName()).isEqualTo("$250.50");
        assertThat(lore.fromMarker(marker))
                .contains(new KitItem.MoneyReward(new BigDecimal("250.50"), RewardOptions.defaults()));
    }

    /**
     * The legacy editor recognised a marker by its display name, so a renamed paper an admin
     * dragged in became a command reward.
     */
    @Test
    void aPaperThatOnlyLooksLikeAMarkerIsNotOne() {
        ItemStack impostor = new ItemStack(Material.PAPER);
        new LegacyItemText().name(impostor, "Command reward");
        new LegacyItemText().lore(impostor, List.of("give {player} diamond 1"));

        assertThat(lore.fromMarker(impostor)).isEmpty();
        assertThat(lore.isMarker(impostor)).isFalse();
        assertThat(lore.isMarker(namedSword())).isFalse();
        assertThat(lore.isMarker(null)).isFalse();
    }

    @Test
    void theChanceStepsByFiveAndWrapsAtBothEnds() {
        assertThat(EditorItemLore.raiseChance(chance(35))).isEqualTo(40);
        assertThat(EditorItemLore.raiseChance(chance(95))).isEqualTo(100);
        assertThat(EditorItemLore.raiseChance(chance(100))).isEqualTo(5);
        assertThat(EditorItemLore.raiseChance(RewardOptions.defaults())).isEqualTo(5);

        assertThat(EditorItemLore.lowerChance(chance(35))).isEqualTo(30);
        assertThat(EditorItemLore.lowerChance(chance(5))).isEqualTo(100);
        assertThat(EditorItemLore.lowerChance(RewardOptions.defaults())).isEqualTo(95);
    }

    private static RewardOptions chance(int percent) {
        return new RewardOptions(percent, Optional.empty(), Optional.empty(), Optional.empty());
    }

    private static ItemStack namedSword() {
        ItemStack sword = new ItemStack(Material.DIAMOND_SWORD);
        new LegacyItemText().name(sword, "Excalibur");
        return sword;
    }
}
