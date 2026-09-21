package com.songoda.ultimatekits.gui.admin;

import com.songoda.core.vortexcore.compatibility.folia.SchedulerTask;
import com.songoda.core.vortexcore.gui.Gui;
import com.songoda.core.vortexcore.text.MiniMessagePlaceholder;
import com.songoda.ultimatekits.api.block.KitBlock;
import com.songoda.ultimatekits.api.block.KitBlockType;
import com.songoda.ultimatekits.api.kit.Kit;
import com.songoda.ultimatekits.gui.GuiStyle;
import com.songoda.ultimatekits.gui.MenuContext;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * What a kit block does and how it is decorated (feature spec 5.10).
 */
public final class BlockEditorGui {

    private static final String NAME = "Gui.BlockEditor";
    private static final int ROWS = 3;
    private static final int TYPE_COLUMN = 2;
    private static final int DECOR_COLUMN = 4;
    private static final int EDIT_KIT_COLUMN = 6;
    private static final int EXIT_COLUMN = 8;

    private final MenuContext context;

    public BlockEditorGui(MenuContext context) {
        this.context = context;
    }

    public void open(Player viewer, KitBlock block, Kit kit, Consumer<Player> switchType,
                     Consumer<Player> decorOptions, Consumer<Player> editKit) {
        GuiStyle style = context.style();
        Gui gui = new Gui(context.title("Gui.BlockEditor.Title",
                new MiniMessagePlaceholder("kit", kit.displayName())), ROWS);
        gui.setCancelClick(true);
        style.applyBorder(gui, ROWS);
        gui.addItem(typeButton(block.type()), GuiStyle.guard(NAME,
                (event, holder, item) -> switchType.accept((Player) event.getWhoClicked())), TYPE_COLUMN, 1);
        gui.addItem(decorButton(), GuiStyle.guard(NAME,
                (event, holder, item) -> decorOptions.accept((Player) event.getWhoClicked())), DECOR_COLUMN, 1);
        gui.addItem(editKitButton(), GuiStyle.guard(NAME,
                (event, holder, item) -> editKit.accept((Player) event.getWhoClicked())), EDIT_KIT_COLUMN, 1);
        gui.addItem(style.exitButton(), GuiStyle.guard(NAME,
                (event, holder, item) -> event.getWhoClicked().closeInventory()), EXIT_COLUMN, 0);
        SchedulerTask refresh = style.startBorderRefresh(context.plugin(), gui, ROWS);
        gui.setOnClose(event -> GuiStyle.cancel(refresh));
        gui.show(viewer);
    }

    private ItemStack typeButton(KitBlockType current) {
        List<String> lore = new ArrayList<>();
        lore.add(context.texts().text("Gui.BlockEditor.Type Lore"));
        for (KitBlockType type : KitBlockType.values()) {
            lore.add(typeLine(type, current));
        }
        return context.style().labelled(new ItemStack(Material.COMPARATOR),
                context.texts().text("Gui.BlockEditor.Type Name"), lore);
    }

    private String typeLine(KitBlockType type, KitBlockType current) {
        String label = context.texts().text("Gui.BlockEditor.Type " + name(type));
        return (type == current ? "<gold>" : "<gray>") + label;
    }

    private ItemStack editKitButton() {
        return context.style().labelled(new ItemStack(Material.DIAMOND_PICKAXE),
                context.texts().text("Gui.BlockEditor.Edit Kit Name"),
                List.of(context.texts().text("Gui.BlockEditor.Edit Kit Lore")));
    }

    private ItemStack decorButton() {
        return context.style().labelled(new ItemStack(Material.POPPY),
                context.texts().text("Gui.BlockEditor.Decor Name"),
                List.of(context.texts().text("Gui.BlockEditor.Decor Lore")));
    }

    private static String name(KitBlockType type) {
        return type.name().charAt(0) + type.name().substring(1).toLowerCase(Locale.ROOT);
    }
}
