package com.songoda.ultimatekits.gui.admin;

import com.songoda.core.vortexcore.gui.Gui;
import com.songoda.core.vortexcore.text.MiniMessagePlaceholder;
import com.songoda.ultimatekits.api.kit.Kit;
import com.songoda.ultimatekits.gui.GuiStyle;
import com.songoda.ultimatekits.gui.MenuContext;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.function.Consumer;

/**
 * How a kit looks in the menus and above its blocks (feature spec 5.9).
 */
public final class GuiOptionsGui {

    private static final String NAME = "Gui.GuiOptions";
    private static final int ROWS = 3;
    private static final int TITLE_COLUMN = 2;
    private static final int DISPLAY_ITEM_COLUMN = 4;
    private static final int HIDDEN_COLUMN = 6;
    private static final int BACK_COLUMN = 0;
    private static final int EXIT_COLUMN = 8;

    private final MenuContext context;

    public GuiOptionsGui(MenuContext context) {
        this.context = context;
    }

    public void open(Player viewer, Kit kit, String titleText, Consumer<Player> back,
                     Consumer<Player> setTitle, Consumer<Player> resetTitle,
                     Consumer<Player> setDisplayItem, Consumer<Player> removeDisplayItem,
                     Consumer<Player> toggleHidden) {
        GuiStyle style = context.style();
        Gui gui = new Gui(context.title("Gui.GuiOptions.Title",
                new MiniMessagePlaceholder("kit", kit.displayName())), ROWS);
        gui.setCancelClick(true);
        style.applyBorder(gui, ROWS);
        gui.addItem(style.labelled(new ItemStack(Material.NAME_TAG),
                        context.texts().text("Gui.GuiOptions.Title Name"),
                        context.texts().lines("Gui.GuiOptions.Title Lore",
                                new MiniMessagePlaceholder("value", titleText))),
                GuiStyle.guard(NAME, (event, holder, item) ->
                        either(event.isRightClick(), resetTitle, setTitle, event)), TITLE_COLUMN, 1);
        gui.addItem(style.labelled(displayIcon(kit),
                        context.texts().text("Gui.GuiOptions.Display Item Name"),
                        context.texts().lines("Gui.GuiOptions.Display Item Lore")),
                GuiStyle.guard(NAME, (event, holder, item) ->
                        either(event.isRightClick(), removeDisplayItem, setDisplayItem, event)),
                DISPLAY_ITEM_COLUMN, 1);
        gui.addItem(style.labelled(new ItemStack(Material.COAL),
                        context.texts().text("Gui.GuiOptions.Hidden Name"),
                        context.texts().lines("Gui.GuiOptions.Hidden Lore", new MiniMessagePlaceholder("value",
                                context.texts().text(kit.hidden()
                                        ? "Gui.GuiOptions.Hidden" : "Gui.GuiOptions.Visible")))),
                GuiStyle.guard(NAME, (event, holder, item) ->
                        toggleHidden.accept((Player) event.getWhoClicked())), HIDDEN_COLUMN, 1);
        gui.addItem(style.backButton(), GuiStyle.guard(NAME,
                (event, holder, item) -> back.accept((Player) event.getWhoClicked())), BACK_COLUMN, 0);
        gui.addItem(style.exitButton(), GuiStyle.guard(NAME,
                (event, holder, item) -> event.getWhoClicked().closeInventory()), EXIT_COLUMN, 0);
        gui.show(viewer);
    }

    private static void either(boolean rightClick, Consumer<Player> onRight, Consumer<Player> onLeft,
                               InventoryClickEvent event) {
        Player clicker = (Player) event.getWhoClicked();
        if (rightClick) {
            onRight.accept(clicker);
            return;
        }
        onLeft.accept(clicker);
    }

    private static ItemStack displayIcon(Kit kit) {
        return kit.displayItem().map(ItemStack::clone).orElseGet(() -> new ItemStack(Material.BEACON));
    }
}
