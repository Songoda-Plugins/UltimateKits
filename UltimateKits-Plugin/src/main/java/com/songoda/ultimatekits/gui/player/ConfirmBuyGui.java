package com.songoda.ultimatekits.gui.player;

import com.songoda.core.vortexcore.gui.Gui;
import com.songoda.core.vortexcore.text.MiniMessagePlaceholder;
import com.songoda.ultimatekits.api.kit.Kit;
import com.songoda.ultimatekits.gui.GuiStyle;
import com.songoda.ultimatekits.gui.MenuContext;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.function.Consumer;

public final class ConfirmBuyGui {

    private static final String NAME = "Gui.Confirm";
    private static final int ROWS = 3;
    private static final int KIT_COLUMN = 4;
    private static final int YES_COLUMN = 2;
    private static final int NO_COLUMN = 6;

    private final MenuContext context;

    public ConfirmBuyGui(MenuContext context) {
        this.context = context;
    }

    public void open(Player viewer, Kit kit, String priceText, Consumer<Player> yes, Consumer<Player> no) {
        GuiStyle style = context.style();
        Gui gui = new Gui(context.title("Gui.Confirm.Title",
                new MiniMessagePlaceholder("price", priceText)), ROWS);
        gui.setCancelClick(true);
        style.applyBorder(gui, ROWS);
        gui.addItem(kitIcon(kit, priceText), KIT_COLUMN, 0);
        gui.addItem(style.button(style.buyButtonMaterial(), "Gui.Confirm.Yes"),
                GuiStyle.click(NAME, yes), YES_COLUMN, 1);
        gui.addItem(style.button(style.exitButtonMaterial(), "Gui.Confirm.No"),
                GuiStyle.click(NAME, no), NO_COLUMN, 1);
        style.show(context.plugin(), gui, ROWS, viewer);
    }

    private ItemStack kitIcon(Kit kit, String priceText) {
        ItemStack icon = kit.displayItem().map(ItemStack::clone)
                .orElseGet(() -> new ItemStack(Material.DIAMOND_HELMET));
        return context.style().labelled(icon, kit.displayName(),
                List.of(context.texts().text("Gui.Confirm.Kit Lore",
                        new MiniMessagePlaceholder("price", priceText))));
    }
}
