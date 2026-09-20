package com.songoda.ultimatekits.gui.player;

import com.songoda.core.vortexcore.compatibility.folia.SchedulerTask;
import com.songoda.core.vortexcore.gui.PaginatedGui;
import com.songoda.core.vortexcore.text.MiniMessagePlaceholder;
import com.songoda.ultimatekits.gui.GuiStyle;
import com.songoda.ultimatekits.gui.MenuButton;
import com.songoda.ultimatekits.gui.MenuContext;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/**
 * One button per category that holds at least one kit the viewer may see, plus the bucket of
 * kits that are in no category (design 7, row 2).
 */
public final class CategorySelectorGui {

    private static final String NAME = "Gui.Categories";
    private static final int INFO_SLOT = 4;
    private static final int EXIT_COLUMN = 4;

    private final MenuContext context;

    public CategorySelectorGui(MenuContext context) {
        this.context = context;
    }

    public void open(Player viewer, List<MenuButton> buttons) {
        GuiStyle style = context.style();
        int rows = style.rowsFor(buttons.size(), candidate -> style.contentSlots(candidate, INFO_SLOT));
        int[] pattern = style.contentSlots(rows, INFO_SLOT);
        PaginatedGui gui = new PaginatedGui(context.title("Gui.Categories.Title"), rows);
        gui.setPageIndicatorSlot(-1);
        gui.setPreviousButtonSupplier(style::previousPageButton);
        gui.setNextButtonSupplier(style::nextPageButton);
        gui.setSlotPattern(pattern);
        style.applyBorder(gui, rows);
        gui.addStaticItem(infoBook(viewer), INFO_SLOT % 9, INFO_SLOT / 9);
        gui.addStaticItem(style.exitButton(), GuiStyle.guard(NAME,
                (event, holder, item) -> event.getWhoClicked().closeInventory()), EXIT_COLUMN, rows - 1);
        for (MenuButton button : buttons) {
            gui.addItem(button.icon(), GuiStyle.guard(NAME,
                    (event, holder, item) -> button.action().accept((Player) event.getWhoClicked())));
        }
        SchedulerTask refresh = style.startBorderRefresh(context.plugin(), gui, rows);
        gui.setOnClose(event -> GuiStyle.cancel(refresh));
        gui.show(viewer);
        style.fillPagingGaps(gui, rows, buttons.size(), pattern.length);
    }

    private ItemStack infoBook(Player viewer) {
        MiniMessagePlaceholder player = new MiniMessagePlaceholder("player", viewer.getName());
        return context.style().labelled(new ItemStack(Material.BOOK),
                context.texts().text("Gui.Categories.Info Name", player),
                context.texts().lines("Gui.Categories.Info Lore", player));
    }
}
