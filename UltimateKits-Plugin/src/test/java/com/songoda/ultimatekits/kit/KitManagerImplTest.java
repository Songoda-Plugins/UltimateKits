package com.songoda.ultimatekits.kit;

import com.songoda.ultimatekits.api.block.BlockPosition;
import com.songoda.ultimatekits.api.block.KitBlock;
import com.songoda.ultimatekits.api.block.KitBlockManager;
import com.songoda.ultimatekits.api.kit.Kit;
import com.songoda.ultimatekits.api.kit.KitCategory;
import com.songoda.ultimatekits.category.CategoryManager;
import com.songoda.ultimatekits.config.GeneralSettingsView;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class KitManagerImplTest {

    private ServerMock server;
    private KitDirectory directory;
    private KitBlockManager blocks;
    private GeneralSettingsView settings;
    private List<KitDefinition> stored;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        stored = new ArrayList<>();
        directory = mock(KitDirectory.class);
        blocks = mock(KitBlockManager.class);
        settings = mock(GeneralSettingsView.class);
        when(directory.load()).thenReturn(stored);
        when(blocks.getBlocks(anyString())).thenReturn(List.of());
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    private CategoryManager categories;

    private KitManagerImpl manager() {
        categories = mock(CategoryManager.class);
        when(categories.get(anyString())).thenReturn(Optional.empty());
        return new KitManagerImpl(directory, categories, blocks, settings);
    }

    private static KitDefinition kit(String key, int order) {
        KitDefinition kit = new KitDefinition(key);
        kit.setOrder(order);
        return kit;
    }

    @Test
    void kitsAreReturnedInOrder() {
        stored.addAll(List.of(kit("second", 1), kit("first", 0)));

        assertThat(manager().getKits()).extracting(Kit::key).containsExactly("first", "second");
    }

    @Test
    void createKitAssignsTheNextOrderAndSaves() {
        stored.add(kit("first", 4));
        KitManagerImpl manager = manager();

        Kit created = manager.createKit("second");

        assertThat(created.order()).isEqualTo(5);
        verify(directory).save((KitDefinition) created);
    }

    @Test
    void createKitRejectsDuplicates() {
        stored.add(kit("tools", 0));
        KitManagerImpl manager = manager();

        assertThatThrownBy(() -> manager.createKit("tools")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void createKitRejectsAKeyHeldByAFileThatCouldNotBeRead() {
        when(directory.exists("tools")).thenReturn(true);
        KitManagerImpl manager = manager();

        assertThatThrownBy(() -> manager.createKit("tools"))
                .isInstanceOf(KitCreationException.class)
                .extracting(e -> ((KitCreationException) e).reason())
                .isEqualTo(KitCreationException.Reason.FILE_EXISTS);
        verify(directory, never()).save(any());
    }

    @Test
    void createKitReportsWhyItRefused() {
        stored.add(kit("tools", 0));
        KitManagerImpl manager = manager();

        assertThatThrownBy(() -> manager.createKit("tools"))
                .isInstanceOf(KitCreationException.class)
                .extracting(e -> ((KitCreationException) e).reason())
                .isEqualTo(KitCreationException.Reason.KIT_EXISTS);
        assertThatThrownBy(() -> manager.createKit("Not A Key"))
                .isInstanceOf(KitCreationException.class)
                .extracting(e -> ((KitCreationException) e).reason())
                .isEqualTo(KitCreationException.Reason.INVALID_KEY);
    }

    @Test
    void aKitPointingAtAMissingCategoryCountsAsUncategorised() {
        KitDefinition orphan = kit("orphan", 0);
        orphan.setCategoryKey("GONE");
        KitDefinition homed = kit("homed", 1);
        homed.setCategoryKey("DONOR");
        stored.addAll(List.of(orphan, homed));
        KitManagerImpl manager = manager();
        KitCategory donor = mock(KitCategory.class);
        when(categories.get("DONOR")).thenReturn(Optional.of(donor));

        assertThat(manager.categoryOf(orphan)).isEmpty();
        assertThat(manager.categoryOf(homed)).contains(donor);
        assertThat(manager.getUncategorisedKits()).extracting(Kit::key).containsExactly("orphan");
    }

    @Test
    void deleteCategoryClearsItFromItsKitsAndSavesOnlyThose() {
        KitDefinition inCategory = kit("donorkit", 0);
        inCategory.setCategoryKey("DONOR");
        stored.addAll(List.of(inCategory, kit("plain", 1)));
        KitManagerImpl manager = manager();

        manager.deleteCategory("DONOR");

        verify(categories).delete("DONOR");
        assertThat(inCategory.categoryKey()).isEmpty();
        verify(directory, times(1)).save(any());
    }

    @Test
    void createKitRejectsInvalidKeys() {
        KitManagerImpl manager = manager();

        assertThatThrownBy(() -> manager.createKit("Not A Key")).isInstanceOf(IllegalArgumentException.class);
        verify(directory, never()).save(any());
    }

    @Test
    void getVisibleKitsHidesHiddenKits() {
        KitDefinition hidden = kit("starter", 0);
        hidden.setHidden(true);
        stored.addAll(List.of(hidden, kit("tools", 1)));
        PlayerMock viewer = server.addPlayer();

        assertThat(manager().getVisibleKits(viewer)).extracting(Kit::key).containsExactly("tools");
    }

    @Test
    void getVisibleKitsIgnorePermissionsUnlessTheSettingIsOn() {
        stored.add(kit("tools", 0));
        PlayerMock viewer = server.addPlayer();

        assertThat(manager().getVisibleKits(viewer)).hasSize(1);
    }

    @Test
    void getVisibleKitsRespectsThePreviewPermissionSetting() {
        stored.addAll(List.of(kit("tools", 0), kit("gear", 1)));
        when(settings.requirePreviewPermission()).thenReturn(true);
        PlayerMock viewer = server.addPlayer();
        viewer.addAttachment(MockBukkit.createMockPlugin(), "ultimatekits.preview.gear", true);

        assertThat(manager().getVisibleKits(viewer)).extracting(Kit::key).containsExactly("gear");
    }

    @Test
    void deleteKitUnbindsItsBlocksAndDeletesTheFile() {
        stored.add(kit("tools", 0));
        BlockPosition position = new BlockPosition("world", 1, 2, 3);
        KitBlock block = mock(KitBlock.class);
        when(block.position()).thenReturn(position);
        when(blocks.getBlocks("tools")).thenReturn(List.of(block));
        KitManagerImpl manager = manager();

        assertThat(manager.deleteKit("tools")).isTrue();

        verify(blocks).unbind(position);
        verify(directory).delete("tools");
        assertThat(manager.getKit("tools")).isEmpty();
    }

    @Test
    void deletingAKitTellsItsListenersSoRecordsKeyedByItsKeyCanGo() {
        stored.add(kit("tools", 0));
        KitManagerImpl manager = manager();
        List<String> deleted = new ArrayList<>();
        manager.addDeletionListener(deleted::add);

        manager.deleteKit("tools");

        assertThat(deleted).containsExactly("tools");
    }

    @Test
    void aDeletionListenerThatThrowsDoesNotStopTheDelete() {
        stored.add(kit("tools", 0));
        KitManagerImpl manager = manager();
        manager.addDeletionListener(key -> {
            throw new IllegalStateException("boom");
        });

        assertThat(manager.deleteKit("tools")).isTrue();
        verify(directory).delete("tools");
    }

    @Test
    void deletingAnUnknownKitTellsNoListener() {
        KitManagerImpl manager = manager();
        List<String> deleted = new ArrayList<>();
        manager.addDeletionListener(deleted::add);

        manager.deleteKit("nope");

        assertThat(deleted).isEmpty();
    }

    @Test
    void deletingAnUnknownKitTouchesNothing() {
        KitManagerImpl manager = manager();

        assertThat(manager.deleteKit("nope")).isFalse();
        verify(directory, never()).delete(anyString());
    }

    @Test
    void moveLeftAtTheFirstPositionIsANoOp() {
        stored.addAll(List.of(kit("first", 0), kit("second", 1)));
        KitManagerImpl manager = manager();

        manager.moveLeft("first");

        assertThat(manager.getKits()).extracting(Kit::key).containsExactly("first", "second");
        verify(directory, never()).save(any());
    }

    @Test
    void moveLeftSwapsWithTheNeighbourAndSavesBothKits() {
        stored.addAll(List.of(kit("first", 0), kit("second", 1)));
        KitManagerImpl manager = manager();

        manager.moveLeft("second");

        assertThat(manager.getKits()).extracting(Kit::key).containsExactly("second", "first");
        verify(directory, times(2)).save(any());
    }

    @Test
    void moveRightAtTheLastPositionIsANoOp() {
        stored.addAll(List.of(kit("first", 0), kit("second", 1)));
        KitManagerImpl manager = manager();

        manager.moveRight("second");

        assertThat(manager.getKits()).extracting(Kit::key).containsExactly("first", "second");
        verify(directory, never()).save(any());
    }

    @Test
    void moveRightSwapsWithTheNeighbour() {
        stored.addAll(List.of(kit("first", 0), kit("second", 1)));
        KitManagerImpl manager = manager();

        manager.moveRight("first");

        assertThat(manager.getKits()).extracting(Kit::key).containsExactly("second", "first");
    }

    @Test
    void getDefinitionExposesTheMutableKit() {
        stored.add(kit("tools", 0));
        KitManagerImpl manager = manager();

        assertThat(manager.getDefinition("tools")).isPresent();
        assertThat(manager.getDefinition("missing")).isEmpty();
    }
}
