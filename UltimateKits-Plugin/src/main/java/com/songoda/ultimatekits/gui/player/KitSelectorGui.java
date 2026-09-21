package com.songoda.ultimatekits.gui.player;

import com.songoda.core.vortexcore.compatibility.folia.SchedulerTask;
import com.songoda.core.vortexcore.gui.PaginatedGui;
import com.songoda.core.vortexcore.text.MiniMessagePlaceholder;
import com.songoda.ultimatekits.api.kit.Kit;
import com.songoda.ultimatekits.gui.GuiStyle;
import com.songoda.ultimatekits.gui.MenuContext;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * The kit list: one button per kit the viewer may see, paged when they do not all fit.
 */
public final class KitSelectorGui {

    private static final String NAME = "Gui.Selector";
    private static final int INFO_SLOT = 4;
    private static final int BACK_SLOT = 0;
    private static final int EXIT_COLUMN = 4;

    /**
     * Reordering is offered to admins only and is not remembered anywhere: every redraw is told
     * again whether it is on.
     */
    public record EditMode(boolean active, Consumer<Player> toggle,
                           BiConsumer<Player, Kit> moveLeft, BiConsumer<Player, Kit> moveRight) {}

    private final MenuContext context;

    public KitSelectorGui(MenuContext context) {
        this.context = context;
    }

    public void open(Player viewer, List<KitSelectorModel.Entry> entries, @Nullable Consumer<Player> back,
                     BiConsumer<Player, Kit> onPreview, BiConsumer<Player, Kit> onClaim,
                     @Nullable EditMode edit) {
        GuiStyle style = context.style();
        int[] reserved = back == null ? new int[]{INFO_SLOT} : new int[]{INFO_SLOT, BACK_SLOT};
        int rows = style.rowsFor(entries.size(), candidate -> style.contentSlots(candidate, reserved));
        int[] pattern = style.contentSlots(rows, reserved);
        PaginatedGui gui = new PaginatedGui(context.title("Gui.Selector.Title"), rows);
        gui.setPageIndicatorSlot(-1);
        gui.setPreviousButtonSupplier(style::previousPageButton);
        gui.setNextButtonSupplier(style::nextPageButton);
        gui.setSlotPattern(pattern);
        style.applyBorder(gui, rows);
        gui.addStaticItem(infoBook(viewer), INFO_SLOT % 9, INFO_SLOT / 9);
        gui.addStaticItem(style.exitButton(), GuiStyle.guard(NAME,
                (event, holder, item) -> event.getWhoClicked().closeInventory()), EXIT_COLUMN, rows - 1);
        if (back != null) {
            gui.addStaticItem(style.backButton(), GuiStyle.guard(NAME,
                    (event, holder, item) -> back.accept((Player) event.getWhoClicked())),
                    BACK_SLOT % 9, BACK_SLOT / 9);
        }
        for (KitSelectorModel.Entry entry : entries) {
            gui.addItem(icon(entry, edit), GuiStyle.guard(NAME, (event, holder, item) ->
                    click(entry.kit(), edit, onPreview, onClaim, event)));
        }
        SchedulerTask refresh = style.startBorderRefresh(context.plugin(), gui, rows);
        gui.setOnClose(event -> GuiStyle.cancel(refresh));
        gui.show(viewer);
        style.fillPagingGaps(gui, rows, entries.size(), pattern.length);
    }

    private void click(Kit kit, @Nullable EditMode edit, BiConsumer<Player, Kit> onPreview,
                       BiConsumer<Player, Kit> onClaim, InventoryClickEvent event) {
        Player clicker = (Player) event.getWhoClicked();
        if (edit != null && event.getClick() == ClickType.MIDDLE) {
            edit.toggle().accept(clicker);
        } else if (edit != null && edit.active()) {
            reorder(kit, edit, clicker, event);
        } else if (event.isRightClick()) {
            onClaim.accept(clicker, kit);
        } else if (event.isLeftClick()) {
            onPreview.accept(clicker, kit);
        }
    }

    private static void reorder(Kit kit, EditMode edit, Player clicker, InventoryClickEvent event) {
        if (event.isRightClick()) {
            edit.moveRight().accept(clicker, kit);
        } else if (event.isLeftClick()) {
            edit.moveLeft().accept(clicker, kit);
        }
    }

    private ItemStack icon(KitSelectorModel.Entry entry, @Nullable EditMode edit) {
        ItemStack icon = entry.icon().clone();
        if (edit == null) {
            return icon;
        }
        context.itemText().lore(icon, edit.active()
                ? context.texts().lines("Gui.Selector.Edit Mode Lore")
                : withHint(entry));
        return icon;
    }

    private List<String> withHint(KitSelectorModel.Entry entry) {
        List<String> lore = new ArrayList<>(entry.lore());
        lore.add(context.texts().text("Gui.Selector.Edit Mode Hint"));
        return lore;
    }

    private ItemStack infoBook(Player viewer) {
        MiniMessagePlaceholder player = new MiniMessagePlaceholder("player", viewer.getName());
        return context.style().labelled(new ItemStack(Material.BOOK),
                context.texts().text("Gui.Selector.Info Name", player),
                context.texts().lines("Gui.Selector.Info Lore", player));
    }
}
