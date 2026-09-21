package com.songoda.ultimatekits.gui.admin;

import com.songoda.ultimatekits.api.block.KitBlockManager;
import com.songoda.ultimatekits.api.kit.Kit;
import com.songoda.ultimatekits.api.kit.KitCategory;
import com.songoda.ultimatekits.category.CategoriesConfig;
import com.songoda.ultimatekits.category.CategoryDefinition;
import com.songoda.ultimatekits.category.CategoryManager;
import com.songoda.ultimatekits.config.GeneralSettingsView;
import com.songoda.ultimatekits.kit.KitDefinition;
import com.songoda.ultimatekits.kit.KitDirectory;
import com.songoda.ultimatekits.kit.KitManagerImpl;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The category editor's four buttons, driven through the services they call. The menu itself is
 * layout; what an admin can do to a category is this.
 */
class CategoryEditorFlowTest {

    private Map<String, CategoryDefinition> stored;
    private CategoryManager categories;
    private KitManagerImpl kits;
    private KitDefinition donorKit;

    @BeforeEach
    void setUp() {
        MockBukkit.mock();
        stored = new LinkedHashMap<>();
        CategoriesConfig config = mock(CategoriesConfig.class);
        when(config.categories()).thenReturn(stored);
        categories = new CategoryManager(config);

        donorKit = new KitDefinition("donor");
        KitDirectory directory = mock(KitDirectory.class);
        when(directory.load()).thenReturn(List.of(donorKit));
        KitBlockManager blocks = mock(KitBlockManager.class);
        when(blocks.getBlocks(anyString())).thenReturn(List.of());
        kits = new KitManagerImpl(directory, categories, blocks, mock(GeneralSettingsView.class));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void creatingACategoryMakesItAppearInTheEditorsList() {
        categories.create("<gold>Donor kits");

        assertThat(categories.all()).singleElement()
                .extracting(KitCategory::displayName).isEqualTo("<gold>Donor kits");
        assertThat(categories.findByDisplayName("donor KITS")).isPresent();
    }

    /**
     * Spec 5.12: no cap. The legacy editor refused an eighth category.
     */
    @Test
    void thereIsNoLimitOnHowManyCategoriesExist() {
        for (int i = 0; i < 12; i++) {
            categories.create("Category " + i);
        }

        assertThat(categories.all()).hasSize(12);
    }

    @Test
    void renamingKeepsTheKeyAndTheKitsAssignedToIt() {
        KitCategory category = categories.create("Donor kits");
        donorKit.setCategoryKey(category.key());

        categories.rename(category.key(), "Supporter kits");

        assertThat(categories.get(category.key()))
                .get().extracting(KitCategory::displayName).isEqualTo("Supporter kits");
        assertThat(kits.categoryOf(donorKit)).get().extracting(KitCategory::key).isEqualTo(category.key());
    }

    @Test
    void theIconFollowsTheItemTheAdminWasHolding() {
        KitCategory category = categories.create("Donor kits");

        categories.setIcon(category.key(), new ItemStack(Material.DIAMOND_BLOCK));

        assertThat(categories.get(category.key()).orElseThrow().icon().getType())
                .isEqualTo(Material.DIAMOND_BLOCK);
    }

    /**
     * Spec 5.12: "Kits will not be removed". They fall back into the uncategorised bucket, which is
     * what {@code KitManagerImpl.deleteCategory} is for.
     */
    @Test
    void removingACategoryKeepsItsKitsAndUncategorisesThem() {
        KitCategory category = categories.create("Donor kits");
        donorKit.setCategoryKey(category.key());

        kits.deleteCategory(category.key());

        assertThat(categories.all()).isEmpty();
        assertThat(kits.getKit("donor")).isPresent();
        assertThat(donorKit.categoryKey()).isEmpty();
        assertThat(kits.getUncategorisedKits()).extracting(Kit::key).containsExactly("donor");
    }

    /**
     * The editor asks this before it calls {@code create}, which would otherwise throw and be
     * reported as an invalid name. Colours and spacing are ignored, exactly as the key derivation
     * ignores them.
     */
    @Test
    void aNameThatWouldClashIsReportedAsTakenBeforeCreateIsCalled() {
        categories.create("Donor kits");

        assertThat(categories.isTaken("<red>donor  KITS")).isTrue();
        assertThat(categories.isTaken("Builder kits")).isFalse();
        assertThat(categories.isTaken("<gold><bold>")).isFalse();
        assertThat(stored).hasSize(1);
    }
}
