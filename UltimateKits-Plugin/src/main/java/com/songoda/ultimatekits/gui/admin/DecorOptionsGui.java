package com.songoda.ultimatekits.gui.admin;

import com.songoda.core.vortexcore.compatibility.folia.SchedulerTask;
import com.songoda.core.vortexcore.gui.Gui;
import com.songoda.core.vortexcore.text.MiniMessagePlaceholder;
import com.songoda.ultimatekits.api.block.DecorFlags;
import com.songoda.ultimatekits.api.block.KitBlock;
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
 * The four decoration switches of one kit block (feature spec 5.11).
 */
public final class DecorOptionsGui {

    private static final String NAME = "Gui.Decor";
    private static final int ROWS = 3;
    private static final int BACK_COLUMN = 0;
    private static final int EXIT_COLUMN = 8;
    private static final int HOLOGRAM_COLUMN = 1;
    private static final int PARTICLE_COLUMN = 3;
    private static final int DISPLAY_ITEM_COLUMN = 5;
    private static final int OVERRIDE_COLUMN = 7;

    private final MenuContext context;

    public DecorOptionsGui(MenuContext context) {
        this.context = context;
    }

    public void open(Player viewer, KitBlock block, Kit kit, Consumer<Player> back,
                     Consumer<Player> toggleHologram, Consumer<Player> toggleParticles,
                     Consumer<Player> toggleDisplayItems, Consumer<Player> toggleOverride) {
        GuiStyle style = context.style();
        DecorFlags flags = block.decor();
        Gui gui = new Gui(context.title("Gui.Decor.Title",
                new MiniMessagePlaceholder("kit", kit.displayName())), ROWS);
        gui.setCancelClick(true);
        style.applyBorder(gui, ROWS);
        toggle(gui, Material.NAME_TAG, "Gui.Decor.Hologram Name", flags.hologram(), List.of(),
                HOLOGRAM_COLUMN, toggleHologram);
        toggle(gui, Material.POTION, "Gui.Decor.Particles Name", flags.particles(), List.of(),
                PARTICLE_COLUMN, toggleParticles);
        toggle(gui, Material.DIAMOND, "Gui.Decor.Display Items Name", flags.displayItems(), List.of(),
                DISPLAY_ITEM_COLUMN, toggleDisplayItems);
        toggle(gui, overrideIcon(kit), "Gui.Decor.Display Item Override Name", flags.displayItemOverride(),
                context.texts().lines("Gui.Decor.Display Item Override Lore"), OVERRIDE_COLUMN, toggleOverride);
        gui.addItem(style.backButton(), GuiStyle.guard(NAME,
                (event, holder, item) -> back.accept((Player) event.getWhoClicked())), BACK_COLUMN, 0);
        gui.addItem(style.exitButton(), GuiStyle.guard(NAME,
                (event, holder, item) -> event.getWhoClicked().closeInventory()), EXIT_COLUMN, 0);
        SchedulerTask refresh = style.startBorderRefresh(context.plugin(), gui, ROWS);
        gui.setOnClose(event -> GuiStyle.cancel(refresh));
        gui.show(viewer);
    }

    private void toggle(Gui gui, Material material, String nameKey, boolean on, List<String> extraLore,
                        int column, Consumer<Player> action) {
        toggle(gui, new ItemStack(material), nameKey, on, extraLore, column, action);
    }

    private void toggle(Gui gui, ItemStack icon, String nameKey, boolean on, List<String> extraLore,
                        int column, Consumer<Player> action) {
        List<String> lore = new ArrayList<>(extraLore);
        lore.add(context.texts().text(on ? "Gui.Decor.Enabled" : "Gui.Decor.Disabled"));
        gui.addItem(context.style().labelled(icon, context.texts().text(nameKey), lore), GuiStyle.guard(NAME,
                (event, holder, item) -> action.accept((Player) event.getWhoClicked())), column, 1);
    }

    private static ItemStack overrideIcon(Kit kit) {
        return kit.displayItem().map(ItemStack::clone).orElseGet(() -> new ItemStack(Material.BEACON));
    }
}
