package com.songoda.ultimatekits.gui.admin;

import com.songoda.core.vortexcore.gui.Gui;
import com.songoda.core.vortexcore.text.MiniMessagePlaceholder;
import com.songoda.ultimatekits.api.kit.Kit;
import com.songoda.ultimatekits.gui.GuiStyle;
import com.songoda.ultimatekits.gui.MenuContext;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.function.Consumer;

/**
 * Delay, category and deletion of one kit (feature spec 5.7).
 */
public final class GeneralOptionsGui {

    private static final String NAME = "Gui.GeneralOptions";
    private static final int ROWS = 3;
    private static final int DELAY_COLUMN = 2;
    private static final int CATEGORY_COLUMN = 4;
    private static final int DESTROY_COLUMN = 6;
    private static final int BACK_COLUMN = 0;
    private static final int EXIT_COLUMN = 8;

    private final MenuContext context;

    public GeneralOptionsGui(MenuContext context) {
        this.context = context;
    }

    public void open(Player viewer, Kit kit, String delayText, String categoryText, Consumer<Player> back,
                     Consumer<Player> changeDelay, Consumer<Player> setCategory,
                     Consumer<Player> clearCategory, Consumer<Player> destroy) {
        GuiStyle style = context.style();
        Gui gui = new Gui(context.title("Gui.GeneralOptions.Title",
                new MiniMessagePlaceholder("kit", kit.displayName())), ROWS);
        gui.setCancelClick(true);
        style.applyBorder(gui, ROWS);
        gui.addItem(option(Material.CLOCK, "Gui.GeneralOptions.Delay Name",
                        "Gui.GeneralOptions.Delay Lore", delayText),
                GuiStyle.guard(NAME, (event, holder, item) ->
                        changeDelay.accept((Player) event.getWhoClicked())), DELAY_COLUMN, 1);
        gui.addItem(option(Material.BOOK, "Gui.GeneralOptions.Category Name",
                        "Gui.GeneralOptions.Category Lore", categoryText),
                GuiStyle.guard(NAME, (event, holder, item) -> {
                    Player clicker = (Player) event.getWhoClicked();
                    if (event.isRightClick()) {
                        clearCategory.accept(clicker);
                    } else {
                        setCategory.accept(clicker);
                    }
                }), CATEGORY_COLUMN, 1);
        gui.addItem(style.labelled(new ItemStack(Material.TNT),
                        context.texts().text("Gui.GeneralOptions.Destroy Name"),
                        context.texts().lines("Gui.GeneralOptions.Destroy Lore")),
                GuiStyle.guard(NAME, (event, holder, item) ->
                        destroy.accept((Player) event.getWhoClicked())), DESTROY_COLUMN, 1);
        gui.addItem(style.backButton(), GuiStyle.guard(NAME,
                (event, holder, item) -> back.accept((Player) event.getWhoClicked())), BACK_COLUMN, 0);
        gui.addItem(style.exitButton(), GuiStyle.guard(NAME,
                (event, holder, item) -> event.getWhoClicked().closeInventory()), EXIT_COLUMN, 0);
        gui.show(viewer);
    }

    private ItemStack option(Material material, String nameKey, String loreKey, String value) {
        return context.style().labelled(new ItemStack(material), context.texts().text(nameKey),
                context.texts().lines(loreKey, new MiniMessagePlaceholder("value", value)));
    }
}
