package com.songoda.ultimatekits.gui.admin;

import com.songoda.core.vortexcore.gui.Gui;
import com.songoda.core.vortexcore.text.MiniMessagePlaceholder;
import com.songoda.ultimatekits.api.kit.Kit;
import com.songoda.ultimatekits.gui.GuiStyle;
import com.songoda.ultimatekits.gui.MenuContext;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Whether a kit is free, sold for money or sold through a link (feature spec 5.8). A price and a
 * link exclude each other; {@code KitDefinition} enforces that, this menu only says so.
 */
public final class SellingOptionsGui {

    private static final String NAME = "Gui.SellingOptions";
    private static final int ROWS = 3;
    private static final int FREE_COLUMN = 2;
    private static final int LINK_COLUMN = 4;
    private static final int PRICE_COLUMN = 6;
    private static final int BACK_COLUMN = 0;
    private static final int EXIT_COLUMN = 8;

    private final MenuContext context;

    public SellingOptionsGui(MenuContext context) {
        this.context = context;
    }

    public void open(Player viewer, Kit kit, String linkText, String priceText, Consumer<Player> back,
                     Consumer<Player> clearSale, Consumer<Player> setLink, Consumer<Player> setPrice) {
        GuiStyle style = context.style();
        Gui gui = new Gui(context.title("Gui.SellingOptions.Title",
                new MiniMessagePlaceholder("kit", kit.displayName())), ROWS);
        gui.setCancelClick(true);
        style.applyBorder(gui, ROWS);
        gui.addItem(notForSaleButton(kit), GuiStyle.guard(NAME, (event, holder, item) ->
                clearSale.accept((Player) event.getWhoClicked())), FREE_COLUMN, 1);
        gui.addItem(option(Material.PAPER, "Gui.SellingOptions.Link Name",
                        "Gui.SellingOptions.Link Lore", linkText),
                GuiStyle.guard(NAME, (event, holder, item) ->
                        setLink.accept((Player) event.getWhoClicked())), LINK_COLUMN, 1);
        gui.addItem(option(Material.SUNFLOWER, "Gui.SellingOptions.Price Name",
                        "Gui.SellingOptions.Price Lore", priceText),
                GuiStyle.guard(NAME, (event, holder, item) ->
                        setPrice.accept((Player) event.getWhoClicked())), PRICE_COLUMN, 1);
        gui.addItem(style.backButton(), GuiStyle.guard(NAME,
                (event, holder, item) -> back.accept((Player) event.getWhoClicked())), BACK_COLUMN, 0);
        gui.addItem(style.exitButton(), GuiStyle.guard(NAME,
                (event, holder, item) -> event.getWhoClicked().closeInventory()), EXIT_COLUMN, 0);
        gui.show(viewer);
    }

    private ItemStack notForSaleButton(Kit kit) {
        List<String> lore = new ArrayList<>();
        lore.add(context.texts().text(kit.isBuyable()
                ? "Gui.SellingOptions.Currently For Sale" : "Gui.SellingOptions.Currently Not For Sale"));
        lore.add(context.texts().text("Gui.SellingOptions.Not For Sale Lore"));
        return context.style().labelled(new ItemStack(Material.BARRIER),
                context.texts().text("Gui.SellingOptions.Not For Sale Name"), lore);
    }

    private ItemStack option(Material material, String nameKey, String loreKey, String value) {
        return context.style().labelled(new ItemStack(material), context.texts().text(nameKey),
                context.texts().lines(loreKey, new MiniMessagePlaceholder("value", value)));
    }
}
