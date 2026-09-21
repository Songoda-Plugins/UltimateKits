package com.songoda.ultimatekits.gui.admin;

import com.songoda.ultimatekits.api.kit.KitItem;
import com.songoda.ultimatekits.api.kit.RewardOptions;
import com.songoda.ultimatekits.economy.Economy;
import com.songoda.ultimatekits.gui.FakeTexts;
import com.songoda.ultimatekits.gui.LegacyItemText;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class EditorSessionTest {

    private static final UUID ADMIN = UUID.fromString("00000000-0000-0000-0000-0000000000e1");

    private final Economy economy = mock(Economy.class);

    private EditorSession session;
    private EditorItemLore markers;
    private Inventory grid;

    @BeforeEach
    void setUp() {
        MockBukkit.mock();
        Plugin plugin = MockBukkit.createMockPlugin();
        when(economy.format(any())).thenAnswer(invocation -> "$" + invocation.getArgument(0));
        markers = new EditorItemLore(plugin, economy, new FakeTexts(), new LegacyItemText());
        session = new EditorSession(ADMIN, "tools");
        grid = Bukkit.createInventory(null, EditorLayout.SIZE);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    /**
     * Design 6.1. The legacy editor stashed and cleared the admin's inventory, so a crash between
     * open and close lost it; here nothing is ever taken away from the admin, and whatever is in
     * the item area comes back exactly as it went in.
     */
    @Test
    void takeItemsFromGridReturnsExactlyThePlacedStacksAndClearsThem() {
        List<ItemStack> placed = List.of(
                new ItemStack(Material.DIAMOND_SWORD),
                new ItemStack(Material.GOLDEN_APPLE, 17),
                enchantedBook(),
                new ItemStack(Material.COOKED_BEEF, 64));
        int[] slots = {10, 13, 26, 43};
        for (int i = 0; i < placed.size(); i++) {
            grid.setItem(slots[i], placed.get(i).clone());
        }
        grid.setItem(EditorLayout.SLOT_FUNCTION_MODE, new ItemStack(Material.PAPER));
        grid.setItem(EditorLayout.SLOT_EXIT, new ItemStack(Material.BARRIER));

        List<ItemStack> returned = session.takeItemsFromGrid(grid, markers);

        assertThat(returned).containsExactlyElementsOf(placed);
        for (int slot : EditorLayout.itemSlots()) {
            assertThat(grid.getItem(slot)).as("item slot " + slot).isNull();
        }
        assertThat(grid.getItem(EditorLayout.SLOT_FUNCTION_MODE)).isNotNull();
        assertThat(grid.getItem(EditorLayout.SLOT_EXIT)).isNotNull();
    }

    @Test
    void takeItemsFromGridLeavesTheMarkersBehindBecauseTheyAreNotItems() {
        grid.setItem(10, markers.commandMarker("say hi"));
        grid.setItem(11, new ItemStack(Material.DIAMOND));
        grid.setItem(12, markers.moneyMarker(new BigDecimal("5")));

        assertThat(session.takeItemsFromGrid(grid, markers))
                .containsExactly(new ItemStack(Material.DIAMOND));
        assertThat(grid.getItem(10)).isNull();
        assertThat(grid.getItem(12)).isNull();
    }

    @Test
    void markersBecomeCommandAndMoneyRewards() {
        grid.setItem(10, markers.commandMarker("give {player} diamond 1"));
        grid.setItem(11, new ItemStack(Material.DIAMOND_SWORD));
        grid.setItem(12, markers.moneyMarker(new BigDecimal("250")));

        assertThat(session.toKitItems(grid, markers)).containsExactly(
                new KitItem.CommandReward("give {player} diamond 1", RewardOptions.defaults()),
                new KitItem.ItemReward(new ItemStack(Material.DIAMOND_SWORD), RewardOptions.defaults()),
                new KitItem.MoneyReward(new BigDecimal("250"), RewardOptions.defaults()));
    }

    /**
     * The option belongs to the reward, not to the slot it was drawn into. Rearranging the item
     * area must not swap a 25 % sword's odds onto the apple that took its place.
     */
    @Test
    void optionsFollowTheItemWhenTheAdminMovesIt() {
        RewardOptions rare = new RewardOptions(25, Optional.empty(), Optional.of("Rare"), Optional.empty());
        session.layOut(List.of(
                new KitItem.ItemReward(new ItemStack(Material.DIAMOND_SWORD), rare),
                new KitItem.ItemReward(new ItemStack(Material.GOLDEN_APPLE), RewardOptions.defaults())));

        grid.setItem(10, new ItemStack(Material.GOLDEN_APPLE));
        grid.setItem(20, new ItemStack(Material.DIAMOND_SWORD));

        assertThat(session.toKitItems(grid, markers)).containsExactly(
                new KitItem.ItemReward(new ItemStack(Material.GOLDEN_APPLE), RewardOptions.defaults()),
                new KitItem.ItemReward(new ItemStack(Material.DIAMOND_SWORD), rare));
    }

    @Test
    void aMarkersOptionsFollowItToo() {
        RewardOptions rich = new RewardOptions(10, Optional.empty(), Optional.empty(), Optional.of("Payday"));
        session.layOut(List.of(
                new KitItem.ItemReward(new ItemStack(Material.STONE), RewardOptions.defaults()),
                new KitItem.MoneyReward(new BigDecimal("40"), rich)));

        grid.setItem(10, markers.moneyMarker(new BigDecimal("40")));
        grid.setItem(11, new ItemStack(Material.STONE));

        assertThat(session.toKitItems(grid, markers)).containsExactly(
                new KitItem.MoneyReward(new BigDecimal("40"), rich),
                new KitItem.ItemReward(new ItemStack(Material.STONE), RewardOptions.defaults()));
    }

    @Test
    void aStackTheAdminJustDraggedInStartsOnTheDefaults() {
        RewardOptions rare = new RewardOptions(25, Optional.empty(), Optional.empty(), Optional.empty());
        session.layOut(List.of(new KitItem.ItemReward(new ItemStack(Material.DIAMOND_SWORD), rare)));

        grid.setItem(10, new ItemStack(Material.COOKED_BEEF, 64));
        grid.setItem(11, new ItemStack(Material.DIAMOND_SWORD));

        assertThat(session.toKitItems(grid, markers)).containsExactly(
                new KitItem.ItemReward(new ItemStack(Material.COOKED_BEEF, 64), RewardOptions.defaults()),
                new KitItem.ItemReward(new ItemStack(Material.DIAMOND_SWORD), rare));
    }

    /**
     * An option is used up once it has been claimed, so a second copy of the same item does not
     * inherit the first one's odds as well.
     */
    @Test
    void anOptionIsClaimedByOneStackOnly() {
        RewardOptions rare = new RewardOptions(25, Optional.empty(), Optional.empty(), Optional.empty());
        session.layOut(List.of(new KitItem.ItemReward(new ItemStack(Material.DIAMOND_SWORD), rare)));

        grid.setItem(10, new ItemStack(Material.DIAMOND_SWORD));
        grid.setItem(11, new ItemStack(Material.DIAMOND_SWORD));

        assertThat(session.toKitItems(grid, markers)).containsExactly(
                new KitItem.ItemReward(new ItemStack(Material.DIAMOND_SWORD), rare),
                new KitItem.ItemReward(new ItemStack(Material.DIAMOND_SWORD), RewardOptions.defaults()));
    }

    @Test
    void anAmountChangeDoesNotCostTheItemItsOptions() {
        RewardOptions rare = new RewardOptions(25, Optional.empty(), Optional.empty(), Optional.empty());
        session.layOut(List.of(new KitItem.ItemReward(new ItemStack(Material.GOLDEN_APPLE, 17), rare)));

        grid.setItem(10, new ItemStack(Material.GOLDEN_APPLE, 3));

        assertThat(session.toKitItems(grid, markers)).containsExactly(
                new KitItem.ItemReward(new ItemStack(Material.GOLDEN_APPLE, 3), rare));
    }

    /**
     * The migration stage imports legacy kits, which had no limit on how many rewards a kit could
     * hold. A kit with more rewards than the item area can show must not lose the remainder to one
     * visit to the editor.
     */
    @Test
    void rewardsTheItemAreaCannotShowSurviveASave() {
        List<KitItem> forty = rewards(40);
        session.layOut(forty);
        assertThat(session.drawn()).hasSize(32);
        int[] slots = EditorLayout.itemSlots();
        for (int i = 0; i < slots.length; i++) {
            grid.setItem(slots[i], ((KitItem.ItemReward) forty.get(i)).item());
        }

        List<KitItem> saved = session.toKitItems(grid, markers);

        assertThat(saved).hasSize(40);
        assertThat(saved).containsExactlyElementsOf(forty);
    }

    @Test
    void removingADrawnRewardKeepsTheOnesTheAreaNeverShowed() {
        List<KitItem> forty = rewards(40);
        session.layOut(forty);
        int[] slots = EditorLayout.itemSlots();
        for (int i = 2; i < slots.length; i++) {
            grid.setItem(slots[i], ((KitItem.ItemReward) forty.get(i)).item());
        }

        List<KitItem> saved = session.toKitItems(grid, markers);

        assertThat(saved).hasSize(38);
        assertThat(saved).containsExactlyElementsOf(forty.subList(2, 40));
    }

    @Test
    void aRewardIsFoundAgainByWhatItIsWhenItHasMoved() {
        List<KitItem> rewards = List.of(
                new KitItem.ItemReward(new ItemStack(Material.DIAMOND_SWORD), RewardOptions.defaults()),
                new KitItem.ItemReward(new ItemStack(Material.GOLDEN_APPLE), RewardOptions.defaults()),
                new KitItem.ItemReward(new ItemStack(Material.COOKED_BEEF), RewardOptions.defaults()));

        assertThat(EditorSession.indexOf(rewards, 1, rewards.get(1))).isEqualTo(1);
        assertThat(EditorSession.indexOf(rewards, 0, rewards.get(2))).isEqualTo(2);
        assertThat(EditorSession.indexOf(rewards, 9, rewards.get(0))).isZero();
        assertThat(EditorSession.indexOf(rewards, 1,
                new KitItem.ItemReward(new ItemStack(Material.BEDROCK), RewardOptions.defaults()))).isEqualTo(-1);
    }

    @Test
    void anInventoryIsOnlyItsOwnSessionsGrid() {
        assertThat(session.isGrid(grid)).isFalse();

        session.attach(grid);

        assertThat(session.isGrid(grid)).isTrue();
        assertThat(session.isGrid(Bukkit.createInventory(null, EditorLayout.SIZE))).isFalse();
        assertThat(session.isGrid(null)).isFalse();
        assertThat(session.grid()).contains(grid);
    }

    @Test
    void theModeStartsOnMovingAndToggles() {
        assertThat(session.functionMode()).isFalse();
        session.toggleFunctionMode();
        assertThat(session.functionMode()).isTrue();
        session.toggleFunctionMode();
        assertThat(session.functionMode()).isFalse();
    }

    private static List<KitItem> rewards(int count) {
        List<KitItem> rewards = new java.util.ArrayList<>();
        for (int i = 1; i <= count; i++) {
            rewards.add(new KitItem.ItemReward(new ItemStack(Material.STONE, i), RewardOptions.defaults()));
        }
        return List.copyOf(rewards);
    }

    private static ItemStack enchantedBook() {
        ItemStack book = new ItemStack(Material.ENCHANTED_BOOK);
        new LegacyItemText().name(book, "Sharpness V");
        new LegacyItemText().lore(book, List.of("A rare find"));
        return book;
    }
}
