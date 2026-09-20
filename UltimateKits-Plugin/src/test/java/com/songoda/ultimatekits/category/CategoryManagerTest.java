package com.songoda.ultimatekits.category;

import com.songoda.ultimatekits.api.kit.KitCategory;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CategoryManagerTest {

    private Map<String, CategoryDefinition> stored;
    private CategoriesConfig config;
    private CategoryManager manager;

    @BeforeEach
    void setUp() {
        MockBukkit.mock();
        stored = new LinkedHashMap<>();
        config = mock(CategoriesConfig.class);
        when(config.categories()).thenReturn(stored);
        manager = new CategoryManager(config);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void createDerivesAnUpperCaseKeyFromTheDisplayName() {
        KitCategory created = manager.create("<gold>Donor kits");

        assertThat(created.key()).isEqualTo("DONOR_KITS");
        assertThat(created.displayName()).isEqualTo("<gold>Donor kits");
        assertThat(stored).containsKey("DONOR_KITS");
        verify(config).save();
    }

    @Test
    void createRejectsADuplicateKey() {
        manager.create("Donor kits");

        assertThatThrownBy(() -> manager.create("<red>donor  KITS"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void createRejectsANameWithoutUsableCharacters() {
        assertThatThrownBy(() -> manager.create("<red><bold>"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void findByDisplayNameIgnoresColoursAndCase() {
        manager.create("<gradient:red:blue>Donor Kits</gradient>");

        assertThat(manager.findByDisplayName("donor kits")).isPresent();
        assertThat(manager.findByDisplayName("<green>DONOR KITS")).isPresent();
        assertThat(manager.findByDisplayName("staff kits")).isEmpty();
    }

    @Test
    void getReturnsTheStoredCategory() {
        manager.create("Donor Kits");

        assertThat(manager.get("DONOR_KITS")).isPresent();
        assertThat(manager.get("missing")).isEmpty();
    }

    @Test
    void allListsCategoriesInInsertionOrder() {
        manager.create("Alpha");
        manager.create("Beta");

        assertThat(manager.all()).extracting(KitCategory::key).containsExactly("ALPHA", "BETA");
    }

    @Test
    void renameKeepsTheKeyAndSaves() {
        manager.create("Alpha");

        manager.rename("ALPHA", "<aqua>Omega");

        assertThat(manager.get("ALPHA")).map(KitCategory::displayName).contains("<aqua>Omega");
        verify(config, times(2)).save();
    }

    @Test
    void setIconStoresACopyOfTheItem() {
        manager.create("Alpha");
        ItemStack icon = new ItemStack(Material.BEACON);

        manager.setIcon("ALPHA", icon);
        icon.setType(Material.DIRT);

        assertThat(manager.get("ALPHA")).map(KitCategory::icon).map(ItemStack::getType)
                .contains(Material.BEACON);
    }

    @Test
    void deleteRemovesTheCategoryAndSaves() {
        manager.create("Alpha");

        manager.delete("ALPHA");

        assertThat(stored).isEmpty();
        verify(config, times(2)).save();
    }

    @Test
    void renamingAnUnknownCategoryChangesNothing() {
        manager.rename("MISSING", "Whatever");
        manager.setIcon("MISSING", new ItemStack(Material.BEACON));
        manager.delete("MISSING");

        assertThat(stored).isEmpty();
        verify(config, times(0)).save();
    }
}
