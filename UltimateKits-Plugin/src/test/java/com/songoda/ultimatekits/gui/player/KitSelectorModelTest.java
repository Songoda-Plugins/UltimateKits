package com.songoda.ultimatekits.gui.player;

import com.songoda.ultimatekits.api.cooldown.CooldownManager;
import com.songoda.ultimatekits.api.kit.Kit;
import com.songoda.ultimatekits.api.kit.KitCategory;
import com.songoda.ultimatekits.api.kit.KitManager;
import com.songoda.ultimatekits.category.CategoryDefinition;
import com.songoda.ultimatekits.config.GeneralSettingsView;
import com.songoda.ultimatekits.economy.Economy;
import com.songoda.ultimatekits.economy.NoEconomy;
import com.songoda.ultimatekits.gui.FakeTexts;
import com.songoda.ultimatekits.gui.LegacyItemText;
import com.songoda.ultimatekits.kit.KitDefinition;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class KitSelectorModelTest {

    private static final UUID VIEWER = UUID.randomUUID();

    private final KitManager kits = mock(KitManager.class);
    private final CooldownManager cooldowns = mock(CooldownManager.class);
    private final Economy economy = new NoEconomy(settings());
    private final FakeTexts texts = new FakeTexts()
            .with("Gui.Selector.Kit Price", "price <price>")
            .with("Gui.Selector.Cooldown", "cooldown <value>")
            .withList("Gui.Selector.Click Hints", List.of("hint one", "hint two"));
    private final Player viewer = mock(Player.class);

    private KitSelectorModel model;

    @BeforeEach
    void setUp() {
        MockBukkit.mock();
        model = new KitSelectorModel(kits, cooldowns, economy, texts, new LegacyItemText());
        when(viewer.getUniqueId()).thenReturn(VIEWER);
        when(viewer.hasPermission(anyString())).thenReturn(true);
        when(cooldowns.getRemaining(any(), any())).thenReturn(Optional.empty());
        when(kits.getCategories()).thenReturn(List.of());
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void onlyTheKitsTheViewerMaySeeAreListed() {
        KitDefinition first = kit("tools");
        KitDefinition second = kit("food");
        when(kits.getVisibleKits(viewer)).thenReturn(List.of(first, second));

        assertThat(model.entries(viewer, null)).extracting(entry -> entry.kit().key())
                .containsExactly("tools", "food");
    }

    @Test
    void aCategoryShowsOnlyItsOwnKits() {
        KitDefinition tools = kit("tools");
        tools.setCategoryKey("GEAR");
        when(kits.getVisibleKits(viewer)).thenReturn(List.of(tools, kit("food")));

        assertThat(model.entries(viewer, "GEAR")).extracting(entry -> entry.kit().key()).containsExactly("tools");
    }

    @Test
    void kitsWithoutALivingCategoryAreTheOtherKits() {
        KitDefinition gear = kit("tools");
        gear.setCategoryKey("GEAR");
        KitDefinition orphan = kit("relic");
        orphan.setCategoryKey("DELETED");
        when(kits.getCategories()).thenReturn(List.of(category("GEAR")));
        when(kits.getVisibleKits(viewer)).thenReturn(List.of(gear, orphan, kit("food")));

        assertThat(model.uncategorisedEntries(viewer)).extracting(entry -> entry.kit().key())
                .containsExactly("relic", "food");
    }

    @Test
    void aReadyKitSaysSo() {
        assertThat(loreOf(kit("tools"))).contains("cooldown General.Cooldown Ready");
    }

    @Test
    void aKitOnCooldownShowsTheRemainingTime() {
        KitDefinition tools = kit("tools");
        when(cooldowns.getRemaining(eq(VIEWER), any())).thenReturn(Optional.of(Duration.ofSeconds(723)));

        assertThat(loreOf(tools)).contains("cooldown 723s");
    }

    @Test
    void aClaimedSingleUseKitSaysItIsSpent() {
        KitDefinition tools = kit("tools");
        tools.setDelaySeconds(-1);
        when(cooldowns.hasClaimed(eq(VIEWER), any())).thenReturn(true);

        assertThat(loreOf(tools)).contains("cooldown General.Cooldown Claimed");
    }

    @Test
    void aKitTheViewerCanNeitherClaimNorBuySaysNoAccess() {
        when(viewer.hasPermission(anyString())).thenReturn(false);

        assertThat(loreOf(kit("tools"))).contains("cooldown General.Cooldown No Access");
    }

    @Test
    void onlyAKitTheViewerCannotGetTellsThemToRankUp() {
        assertThat(loreOf(kit("tools"))).doesNotContain("Gui.Selector.Rank Up Hint");

        when(viewer.hasPermission(anyString())).thenReturn(false);
        assertThat(loreOf(kit("tools"))).contains("Gui.Selector.Rank Up Hint");
    }

    @Test
    void aPricedKitShowsItsPriceUntilTheViewerMayClaimItForFree() {
        KitDefinition tools = kit("tools");
        tools.setPrice(new BigDecimal("250"));
        when(viewer.hasPermission("ultimatekits.claim.tools")).thenReturn(false);

        assertThat(loreOf(tools)).contains("price $250");

        when(viewer.hasPermission("ultimatekits.claim.tools")).thenReturn(true);
        assertThat(loreOf(tools)).contains("Gui.Selector.Kit Free");
    }

    @Test
    void aLinkKitSaysItIsBoughtElsewhere() {
        KitDefinition tools = kit("tools");
        tools.setLink("https://example.invalid");
        when(viewer.hasPermission("ultimatekits.claim.tools")).thenReturn(false);

        assertThat(loreOf(tools)).contains("Gui.Selector.Kit Link");
    }

    @Test
    void theIconIsTheKitsDisplayItemAndCarriesTheLore() {
        KitDefinition tools = kit("tools");
        tools.setTitle("Tool Box");
        tools.setDisplayItem(new ItemStack(Material.DIAMOND_PICKAXE));
        when(kits.getVisibleKits(viewer)).thenReturn(List.of(tools));

        KitSelectorModel.Entry entry = model.entries(viewer, null).get(0);

        assertThat(entry.icon().getType()).isEqualTo(Material.DIAMOND_PICKAXE);
        assertThat(entry.icon().getItemMeta().getDisplayName()).isEqualTo("Tool Box");
        assertThat(entry.icon().getItemMeta().getLore()).containsExactly(
                "cooldown General.Cooldown Ready", "hint one", "hint two");
    }

    @Test
    void aKitWithoutADisplayItemFallsBackToABook() {
        when(kits.getVisibleKits(viewer)).thenReturn(List.of(kit("tools")));

        assertThat(model.entries(viewer, null).get(0).icon().getType()).isEqualTo(Material.ENCHANTED_BOOK);
    }

    private List<String> loreOf(Kit kit) {
        when(kits.getVisibleKits(viewer)).thenReturn(List.of(kit));
        return model.entries(viewer, null).get(0).lore();
    }

    private static KitDefinition kit(String key) {
        return new KitDefinition(key);
    }

    private static KitCategory category(String key) {
        return CategoryDefinition.of(key, key);
    }

    private static GeneralSettingsView settings() {
        GeneralSettingsView settings = mock(GeneralSettingsView.class);
        when(settings.currencySymbol()).thenReturn("$");
        return settings;
    }
}
