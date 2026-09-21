package com.songoda.ultimatekits.gui.player;

import com.songoda.core.vortexcore.compatibility.folia.SchedulerTask;
import com.songoda.core.vortexcore.gui.PaginatedGui;
import com.songoda.core.vortexcore.text.MiniMessagePlaceholder;
import com.songoda.ultimatekits.api.kit.Kit;
import com.songoda.ultimatekits.gui.GuiStyle;
import com.songoda.ultimatekits.gui.MenuContext;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Every reward in a kit as the player would receive it, with a buy button when the kit is for
 * sale. It pages rather than dropping rewards it cannot fit: a preview that quietly omits a
 * reward would be lying about what the kit gives.
 */
public final class PreviewGui {

    private static final String NAME = "Gui.Preview";
    private static final int EXIT_SLOT = 8;
    private static final int BACK_SLOT = 0;
    private static final int EDIT_SLOT = 4;
    private static final int BUY_COLUMN = 4;

    public record BuyOption(String priceText, boolean free, Consumer<Player> action) {}

    private final MenuContext context;

    public PreviewGui(MenuContext context) {
        this.context = context;
    }

    public void open(Player viewer, Kit kit, List<ItemStack> items, @Nullable Consumer<Player> back,
                     @Nullable BuyOption buy, @Nullable Consumer<Player> edit) {
        GuiStyle style = context.style();
        int[] reserved = reservedSlots(back, edit);
        int rows = style.rowsFor(items.size(), candidate -> style.contentSlots(candidate, reserved));
        int[] pattern = style.contentSlots(rows, reserved);
        PaginatedGui gui = new PaginatedGui(
                context.title("Gui.Preview.Title", new MiniMessagePlaceholder("kit", kit.displayName())), rows);
        gui.setPageIndicatorSlot(-1);
        gui.setPreviousButtonSupplier(style::previousPageButton);
        gui.setNextButtonSupplier(style::nextPageButton);
        gui.setSlotPattern(pattern);
        style.applyBorder(gui, rows);
        items.forEach(gui::addItem);
        gui.addStaticItem(style.exitButton(), GuiStyle.guard(NAME,
                (event, holder, item) -> event.getWhoClicked().closeInventory()), EXIT_SLOT % 9, EXIT_SLOT / 9);
        if (back != null) {
            gui.addStaticItem(style.backButton(), GuiStyle.guard(NAME,
                    (event, holder, item) -> back.accept((Player) event.getWhoClicked())),
                    BACK_SLOT % 9, BACK_SLOT / 9);
        }
        if (edit != null) {
            gui.addStaticItem(editButton(), GuiStyle.guard(NAME,
                    (event, holder, item) -> edit.accept((Player) event.getWhoClicked())),
                    EDIT_SLOT % 9, EDIT_SLOT / 9);
        }
        if (buy != null) {
            gui.addStaticItem(style.buyButton(buy.priceText(), buy.free()), GuiStyle.guard(NAME,
                    (event, holder, item) -> buy.action().accept((Player) event.getWhoClicked())),
                    BUY_COLUMN, rows - 1);
        }
        SchedulerTask refresh = style.startBorderRefresh(context.plugin(), gui, rows);
        gui.setOnClose(event -> GuiStyle.cancel(refresh));
        gui.show(viewer);
        style.fillPagingGaps(gui, rows, items.size(), pattern.length);
    }

    private static int[] reservedSlots(@Nullable Consumer<Player> back, @Nullable Consumer<Player> edit) {
        List<Integer> reserved = new ArrayList<>(List.of(EXIT_SLOT));
        if (back != null) {
            reserved.add(BACK_SLOT);
        }
        if (edit != null) {
            reserved.add(EDIT_SLOT);
        }
        return reserved.stream().mapToInt(Integer::intValue).toArray();
    }

    private ItemStack editButton() {
        return context.style().labelled(new ItemStack(Material.ANVIL),
                context.texts().text("Gui.Preview.Edit Name"),
                List.of(context.texts().text("Gui.Preview.Edit Lore")));
    }
}
