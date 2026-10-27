package com.songoda.ultimatekits.gui;

import com.songoda.ultimatekits.config.InterfaceSettingsView;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Supplier;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

class GuiStyleTest {

    private static final int MAX_ROWS = 6;

    /** What the preview reserves: the exit button, and the back button when it has one. */
    private static final int[] PREVIEW_BUTTONS = {8, 0};

    private final Settings settings = new Settings();
    private final GuiStyle style = new GuiStyle(settings, new FakeTexts(), new LegacyItemText(), (head, texture) -> { }, new Random(1));

    @BeforeEach
    void setUp() {
        MockBukkit.mock();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void borderedContentSlotsAreTheInnerGridWithoutTheBottomRow() {
        assertThat(style.contentSlots(3)).containsExactly(10, 11, 12, 13, 14, 15, 16);
        assertThat(style.contentSlots(6)).hasSize(28).startsWith(10).endsWith(43);
    }

    @Test
    void borderlessContentSlotsAreTheWholeGridWithoutTheBottomRow() {
        settings.noBorders = true;

        assertThat(style.contentSlots(3)).hasSize(18).startsWith(0).endsWith(17);
        assertThat(style.contentSlots(6)).hasSize(45).startsWith(0).endsWith(44);
    }

    @Test
    void reservedButtonSlotsAreNeverContentSlots() {
        settings.noBorders = true;

        assertThat(style.contentSlots(3, 0, 4, 8)).doesNotContain(0, 4, 8).hasSize(15);
        assertThat(style.contentSlots(3, PREVIEW_BUTTONS)).doesNotContain(0, 8).hasSize(16);
    }

    @Test
    void theBottomRowIsNeverAContentSlot() {
        settings.noBorders = true;

        for (int rows = 3; rows <= MAX_ROWS; rows++) {
            int bottom = (rows - 1) * 9;
            assertThat(IntStream.of(style.contentSlots(rows)).max().orElseThrow()).isLessThan(bottom);
        }
    }

    @Test
    void theBorderedGridGrowsSevenSlotsPerRow() {
        assertThat(rowsForPreview(0)).isEqualTo(3);
        assertThat(rowsForPreview(7)).isEqualTo(3);
        assertThat(rowsForPreview(8)).isEqualTo(4);
        assertThat(rowsForPreview(14)).isEqualTo(4);
        assertThat(rowsForPreview(15)).isEqualTo(5);
        assertThat(rowsForPreview(21)).isEqualTo(5);
        assertThat(rowsForPreview(22)).isEqualTo(6);
        assertThat(rowsForPreview(28)).isEqualTo(6);
        assertThat(rowsForPreview(29)).isEqualTo(6);
        assertThat(rowsForPreview(32)).isEqualTo(6);
    }

    @Test
    void theBorderlessGridGrowsNineSlotsPerRowMinusItsButtons() {
        settings.noBorders = true;

        assertThat(rowsForPreview(16)).isEqualTo(3);
        assertThat(rowsForPreview(17)).isEqualTo(4);
        assertThat(rowsForPreview(25)).isEqualTo(4);
        assertThat(rowsForPreview(26)).isEqualTo(5);
        assertThat(rowsForPreview(34)).isEqualTo(5);
        assertThat(rowsForPreview(35)).isEqualTo(6);
        assertThat(rowsForPreview(43)).isEqualTo(6);
    }

    /**
     * The point of the sizing: every reward gets a slot of its own, none of them a slot a button
     * already owns. Rewards are laid into the pattern in order and start a new page when it is
     * full, which is how {@code PaginatedGui} pages them.
     */
    @ParameterizedTest
    @ValueSource(ints = {0, 1, 7, 8, 14, 15, 21, 22, 23, 28, 29, 32})
    void everyRewardLandsInAFreeSlotOfItsOwnInBothModes(int rewards) {
        for (boolean borderless : new boolean[]{false, true}) {
            settings.noBorders = borderless;
            int rows = rowsForPreview(rewards);
            int[] pattern = style.contentSlots(rows, PREVIEW_BUTTONS);

            assertThat(rows == MAX_ROWS || pattern.length >= rewards)
                    .as("%d rewards, %d rows, %d slots, borderless=%s", rewards, rows, pattern.length, borderless)
                    .isTrue();
            assertThat(placements(rewards, pattern))
                    .as("%d rewards, borderless=%s", rewards, borderless)
                    .doesNotHaveDuplicates()
                    .hasSize(rewards)
                    .allSatisfy(placement -> {
                        assertThat(placement.slot()).isNotIn(8, 0);
                        assertThat(placement.slot()).isLessThan((rows - 1) * 9);
                        assertThat(pattern).contains(placement.slot());
                    });
        }
    }

    /**
     * The core draws the paging buttons from inside its own click handling, where nothing of ours
     * can catch a throw, so the supplier has to.
     */
    @Test
    void aPagingButtonThatCannotBeDrawnLeavesItsSlotEmpty() {
        Supplier<ItemStack> guarded = GuiStyle.pagingButton("Gui.Preview", () -> {
            throw new IllegalStateException("the language file went away");
        });

        assertThat(guarded.get()).isNull();
    }

    @Test
    void aPagingButtonThatCanBeDrawnIsPassedThrough() {
        ItemStack button = new ItemStack(Material.PLAYER_HEAD);

        assertThat(GuiStyle.pagingButton("Gui.Preview", () -> button).get()).isSameAs(button);
    }

    @Test
    void theBackAndPagingButtonsAreArrowHeads() {
        Map<ItemStack, String> textures = new IdentityHashMap<>();
        GuiStyle buttons = new GuiStyle(settings, new FakeTexts(), new LegacyItemText(), textures::put, new Random(1));
        String left = "http://textures.minecraft.net/texture/3ebf907494a935e955bfcadab81beafb90fb9be49c7026ba97d798d5f1a23";
        String right = "http://textures.minecraft.net/texture/1b6f1a25b6bc199946472aedb370522584ff6f4e83221e5946bd2e41b5ca13b";

        ItemStack back = buttons.backButton();
        ItemStack previous = buttons.previousPageButton();
        ItemStack next = buttons.nextPageButton();

        assertThat(List.of(back, previous, next)).allSatisfy(button -> assertThat(button.getType()).isEqualTo(Material.PLAYER_HEAD));
        assertThat(textures).containsOnlyKeys(back, previous, next);
        assertThat(textures.get(back)).isEqualTo(left);
        assertThat(textures.get(previous)).isEqualTo(left);
        assertThat(textures.get(next)).isEqualTo(right);
    }

    private static List<Placement> placements(int rewards, int[] pattern) {
        List<Placement> placements = new ArrayList<>();
        for (int reward = 0; reward < rewards; reward++) {
            placements.add(new Placement(reward / pattern.length, pattern[reward % pattern.length]));
        }
        return placements;
    }

    private record Placement(int page, int slot) {}

    private int rowsForPreview(int itemCount) {
        return style.rowsFor(itemCount, rows -> style.contentSlots(rows, PREVIEW_BUTTONS));
    }

    private static final class Settings implements InterfaceSettingsView {

        private boolean noBorders;

        @Override
        public Material exitButton() {
            return Material.OAK_DOOR;
        }

        @Override
        public Material buyButton() {
            return Material.EMERALD;
        }

        @Override
        public Material glassBackground() {
            return Material.GRAY_STAINED_GLASS_PANE;
        }

        @Override
        public Material glassEdge() {
            return Material.BLUE_STAINED_GLASS_PANE;
        }

        @Override
        public Material glassCorner() {
            return Material.LIGHT_BLUE_STAINED_GLASS_PANE;
        }

        @Override
        public boolean rainbowGlass() {
            return false;
        }

        @Override
        public boolean noBorders() {
            return noBorders;
        }
    }
}
