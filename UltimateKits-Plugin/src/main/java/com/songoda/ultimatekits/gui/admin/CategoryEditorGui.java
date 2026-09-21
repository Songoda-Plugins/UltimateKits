package com.songoda.ultimatekits.gui.admin;

import com.songoda.core.vortexcore.gui.PaginatedGui;
import com.songoda.ultimatekits.api.kit.KitCategory;
import com.songoda.ultimatekits.gui.GuiStyle;
import com.songoda.ultimatekits.gui.MenuContext;
import org.bukkit.Material;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * Creating, renaming, re-iconing and removing categories (feature spec 5.12). Removing a category
 * keeps its kits; they fall back into the "other kits" bucket.
 */
public final class CategoryEditorGui {

    private static final String NAME = "Gui.CategoryEditor";
    private static final int CREATE_SLOT = 4;
    private static final int EXIT_SLOT = 8;

    public record Actions(Consumer<Player> create,
                          BiConsumer<Player, KitCategory> rename,
                          BiConsumer<Player, KitCategory> setIcon,
                          BiConsumer<Player, KitCategory> delete) {}

    private final MenuContext context;

    public CategoryEditorGui(MenuContext context) {
        this.context = context;
    }

    public void open(Player viewer, List<KitCategory> categories, Actions actions) {
        GuiStyle style = context.style();
        int[] reserved = {CREATE_SLOT, EXIT_SLOT};
        int rows = style.rowsFor(categories.size(), candidate -> style.contentSlots(candidate, reserved));
        int[] pattern = style.contentSlots(rows, reserved);
        PaginatedGui gui = new PaginatedGui(context.title("Gui.CategoryEditor.Title"), rows);
        gui.setPageIndicatorSlot(-1);
        gui.setPreviousButtonSupplier(style::previousPageButton);
        gui.setNextButtonSupplier(style::nextPageButton);
        gui.setSlotPattern(pattern);
        style.applyBorder(gui, rows);
        gui.addStaticItem(createButton(), GuiStyle.guard(NAME, (event, holder, item) ->
                actions.create().accept((Player) event.getWhoClicked())), CREATE_SLOT % 9, CREATE_SLOT / 9);
        gui.addStaticItem(style.exitButton(), GuiStyle.guard(NAME,
                (event, holder, item) -> event.getWhoClicked().closeInventory()), EXIT_SLOT % 9, EXIT_SLOT / 9);
        for (KitCategory category : categories) {
            gui.addItem(icon(category), GuiStyle.guard(NAME, (event, holder, item) ->
                    click(actions, category, event)));
        }
        gui.show(viewer);
        style.fillPagingGaps(gui, rows, categories.size(), pattern.length);
    }

    private static void click(Actions actions, KitCategory category, InventoryClickEvent event) {
        Player clicker = (Player) event.getWhoClicked();
        if (event.getClick() == ClickType.MIDDLE) {
            actions.setIcon().accept(clicker, category);
        } else if (event.isRightClick()) {
            actions.delete().accept(clicker, category);
        } else if (event.isLeftClick()) {
            actions.rename().accept(clicker, category);
        }
    }

    private ItemStack createButton() {
        return context.style().labelled(new ItemStack(Material.LIME_DYE),
                context.texts().text("Gui.CategoryEditor.Create Name"),
                List.of(context.texts().text("Gui.CategoryEditor.Create Lore")));
    }

    private ItemStack icon(KitCategory category) {
        return context.style().labelled(category.icon().clone(), category.displayName(),
                context.texts().lines("Gui.CategoryEditor.Category Lore"));
    }
}
