package com.songoda.ultimatekits.gui.admin;

import com.songoda.core.text.MiniMessagePlaceholder;
import com.songoda.core.text.lang.Lang;
import com.songoda.ultimatekits.api.block.KitBlockManager;
import com.songoda.ultimatekits.api.kit.KitItem;
import com.songoda.ultimatekits.api.kit.RewardOptions;
import com.songoda.ultimatekits.category.CategoryManager;
import com.songoda.ultimatekits.config.GeneralSettingsView;
import com.songoda.ultimatekits.config.InterfaceSettingsView;
import com.songoda.ultimatekits.economy.Economy;
import com.songoda.ultimatekits.gui.FakeTexts;
import com.songoda.ultimatekits.gui.GuiStyle;
import com.songoda.ultimatekits.gui.LegacyItemText;
import com.songoda.ultimatekits.gui.MenuContext;
import com.songoda.ultimatekits.gui.Prompts;
import com.songoda.ultimatekits.kit.KitDefinition;
import com.songoda.ultimatekits.kit.KitDirectory;
import com.songoda.ultimatekits.kit.KitManagerImpl;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.MockedStatic;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.when;

/**
 * The close paths of design 6.1, driven through the real {@code KitEditor} with a real inventory.
 * The menu itself cannot be built here - the core's {@code Gui} needs the Adventure bridge, which
 * refuses to install outside a server - but everything the close does is below that.
 */
class KitEditorTest {

    private ItemStack sword;
    private ItemStack apples;

    private ServerMock server;
    private PlayerMock admin;
    private UUID adminId;
    private KitDefinition kit;
    private KitManagerImpl kits;
    private KitDirectory directory;
    private EditorSessions sessions;
    private KitEditor editor;
    private MockedStatic<Lang> lang;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        sword = new ItemStack(Material.DIAMOND_SWORD);
        apples = new ItemStack(Material.GOLDEN_APPLE, 17);
        Plugin plugin = MockBukkit.createMockPlugin();
        lang = mockStatic(Lang.class);
        lang.when(() -> Lang.getString(anyString())).thenAnswer(invocation -> invocation.getArgument(0));
        admin = server.addPlayer("Admin");
        adminId = admin.getUniqueId();

        kit = new KitDefinition("tools");
        directory = mock(KitDirectory.class);
        when(directory.load()).thenReturn(List.of(kit));
        KitBlockManager blocks = mock(KitBlockManager.class);
        when(blocks.getBlocks(anyString())).thenReturn(List.of());
        CategoryManager categories = mock(CategoryManager.class);
        kits = new KitManagerImpl(directory, categories, blocks, mock(GeneralSettingsView.class));

        Economy economy = mock(Economy.class);
        MenuContext context = new MenuContext(plugin,
                new GuiStyle(mock(InterfaceSettingsView.class), new FakeTexts(), new LegacyItemText(), (head, texture) -> { }, new Random()),
                new FakeTexts(), new LegacyItemText());
        sessions = new EditorSessions();
        editor = new KitEditor(context, kits, categories, economy, new Prompts(), sessions);
    }

    @AfterEach
    void tearDown() {
        lang.close();
        MockBukkit.unmock();
    }

    /**
     * What the admin put into the item area is now in the kit. Handing it back as well gave the
     * admin a fresh copy of every reward each time a prompt or sub-menu closed the grid.
     */
    @Test
    void closingTheEditorMovesTheItemAreaIntoTheKit() {
        Inventory grid = openEditorOn(sessions.start(adminId, "tools"), sword, apples);

        editor.onClosed(closeEventFor(grid));

        assertThat(sessions.get(adminId)).isEmpty();
        assertThat(handedBack()).isEmpty();
        assertThat(kit.items()).containsExactly(
                new KitItem.ItemReward(sword, RewardOptions.defaults()),
                new KitItem.ItemReward(apples, RewardOptions.defaults()));
        assertThat(grid.getItem(EditorLayout.itemSlots()[0])).isNull();
    }

    /**
     * The window the prompt flow opened: a pending chat prompt, then {@code /kitadmin edit} while
     * it is pending, then an answer in chat - the callback opens an editor while one is on screen.
     * The close event that arrives for the menu being replaced must not end the session of the one
     * replacing it, or every button in the visible editor is dead and its items are destroyed on
     * the next close.
     */
    @Test
    void aCloseFromAReplacedEditorLeavesTheOneOnScreenAlive() {
        EditorSession replaced = sessions.start(adminId, "tools");
        Inventory replacedGrid = openEditorOn(replaced);
        EditorSession onScreen = sessions.start(adminId, "tools");
        Inventory onScreenGrid = openEditorOn(onScreen, sword);

        editor.onClosed(closeEventFor(replacedGrid));

        assertThat(sessions.get(adminId)).contains(onScreen);
        assertThat(onScreenGrid.getItem(EditorLayout.itemSlots()[0])).isEqualTo(sword);
        assertThat(handedBack()).isEmpty();
    }

    @Test
    void theEditorOnScreenStillSavesItsItemsAfterwards() {
        sessions.start(adminId, "tools");
        Inventory replacedGrid = openEditorOn(sessions.get(adminId).orElseThrow());
        EditorSession onScreen = sessions.start(adminId, "tools");
        Inventory onScreenGrid = openEditorOn(onScreen, sword);
        editor.onClosed(closeEventFor(replacedGrid));

        editor.onClosed(closeEventFor(onScreenGrid));

        assertThat(sessions.get(adminId)).isEmpty();
        assertThat(handedBack()).isEmpty();
        assertThat(kit.items()).containsExactly(new KitItem.ItemReward(sword, RewardOptions.defaults()));
    }

    /**
     * The legacy importer can produce a kit with more rewards than the item area has slots. Opening
     * and closing the editor must not be what deletes them.
     */
    @Test
    void aKitWithMoreRewardsThanTheAreaShowsKeepsThemAllAcrossAnOpenAndClose() {
        kit.setItems(rewards(40));
        Inventory grid = drawEditorFor(sessions.start(adminId, "tools"));

        editor.onClosed(closeEventFor(grid));

        assertThat(kit.items()).hasSize(40);
        assertThat(((KitItem.ItemReward) kit.items().get(39)).item().getAmount()).isEqualTo(40);
    }

    @Test
    void aRewardIsRefusedOnceTheItemAreaIsFull() {
        kit.setItems(rewards(EditorLayout.itemSlots().length));

        boolean added = editor.append("tools", new KitItem.CommandReward("say hi", RewardOptions.defaults()));

        assertThat(added).isFalse();
        assertThat(kit.items()).hasSize(EditorLayout.itemSlots().length);
        assertThat(kit.items()).noneMatch(KitItem.CommandReward.class::isInstance);
    }

    @Test
    void aRewardIsAcceptedWhileTheItemAreaStillHasRoom() {
        kit.setItems(rewards(EditorLayout.itemSlots().length - 1));

        boolean added = editor.append("tools", new KitItem.CommandReward("say hi", RewardOptions.defaults()));

        assertThat(added).isTrue();
        assertThat(kit.items()).hasSize(EditorLayout.itemSlots().length);
        assertThat(kit.items()).last().isEqualTo(
                new KitItem.CommandReward("say hi", RewardOptions.defaults()));
    }

    /**
     * "Changes saved" belongs at the end of an editing session, not on every hop the plugin makes
     * between its own menus.
     */
    @Test
    void theAdminIsToldTheKitWasSavedWhenTheyFinish() {
        Inventory grid = openEditorOn(sessions.start(adminId, "tools"), sword);

        editor.onClosed(closeEventFor(grid));

        lang.verify(() -> Lang.send(any(), eq("Commands.Kit Saved"), any(MiniMessagePlaceholder.class)));
    }

    @Test
    void aCloseTheEditorItselfMadeToShowAnotherMenuSaysNothing() {
        EditorSession session = sessions.start(adminId, "tools");
        Inventory grid = openEditorOn(session, sword);
        session.markReopening();

        editor.onClosed(closeEventFor(grid));

        lang.verify(() -> Lang.send(any(), eq("Commands.Kit Saved"), any(MiniMessagePlaceholder.class)),
                never());
        assertThat(handedBack()).isEmpty();
        assertThat(kit.items()).hasSize(1);
    }

    @Test
    void quittingWithAnEditorOpenSavesTheItemsIntoTheKit() {
        openEditorOn(sessions.start(adminId, "tools"), sword, apples);

        editor.onSessionEnd(adminId);

        assertThat(sessions.get(adminId)).isEmpty();
        assertThat(kit.items()).hasSize(2);
        assertThat(handedBack()).isEmpty();
    }

    @Test
    void disableSavesWhateverAnEditorStillHolds() {
        openEditorOn(sessions.start(adminId, "tools"), sword);

        editor.closeAll();

        assertThat(sessions.all()).isEmpty();
        assertThat(kit.items()).hasSize(1);
        assertThat(handedBack()).isEmpty();
    }

    /**
     * Design 6.1: whatever the admin put into the item area must end up somewhere. When the kit
     * did not take it, the admin does.
     */
    @Test
    void aKitDestroyedWhileItsEditorWasOpenGivesTheItemsBack() {
        Inventory grid = openEditorOn(sessions.start(adminId, "tools"), sword, apples);
        kits.deleteKit("tools");

        editor.onClosed(closeEventFor(grid));

        assertThat(handedBack()).containsExactly(sword, apples);
    }

    @Test
    void aSaveThatFailsGivesTheItemsBack() {
        Inventory grid = openEditorOn(sessions.start(adminId, "tools"), sword, apples);
        doThrow(new IllegalStateException("disk full")).when(directory).save(kit);

        assertThatThrownBy(() -> editor.onClosed(closeEventFor(grid))).hasMessage("disk full");

        assertThat(handedBack()).containsExactly(sword, apples);
    }

    private Inventory openEditorOn(EditorSession session, ItemStack... items) {
        Inventory grid = Bukkit.createInventory(null, EditorLayout.SIZE);
        session.attach(grid);
        session.layOut(List.of());
        int[] slots = EditorLayout.itemSlots();
        for (int i = 0; i < items.length; i++) {
            grid.setItem(slots[i], items[i].clone());
        }
        return grid;
    }

    /**
     * What {@code open} does to the grid, minus the {@code Gui} it cannot build here.
     */
    private Inventory drawEditorFor(EditorSession session) {
        Inventory grid = Bukkit.createInventory(null, EditorLayout.SIZE);
        session.attach(grid);
        session.layOut(kit.items());
        int[] slots = EditorLayout.itemSlots();
        List<KitItem> drawn = session.drawn();
        for (int i = 0; i < drawn.size(); i++) {
            grid.setItem(slots[i], ((KitItem.ItemReward) drawn.get(i)).item());
        }
        return grid;
    }

    private static List<KitItem> rewards(int count) {
        List<KitItem> rewards = new ArrayList<>();
        for (int i = 1; i <= count; i++) {
            rewards.add(new KitItem.ItemReward(new ItemStack(Material.STONE, i), RewardOptions.defaults()));
        }
        return List.copyOf(rewards);
    }

    private InventoryCloseEvent closeEventFor(Inventory grid) {
        return new InventoryCloseEvent(admin.openInventory(grid));
    }

    private List<ItemStack> handedBack() {
        return Arrays.stream(admin.getInventory().getContents())
                .filter(item -> item != null && item.getType() != Material.AIR)
                .toList();
    }
}
