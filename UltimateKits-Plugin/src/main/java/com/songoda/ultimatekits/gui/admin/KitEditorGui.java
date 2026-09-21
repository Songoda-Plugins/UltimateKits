package com.songoda.ultimatekits.gui.admin;

import com.songoda.core.vortexcore.gui.Gui;
import com.songoda.core.vortexcore.text.MiniMessagePlaceholder;
import com.songoda.ultimatekits.api.kit.Kit;
import com.songoda.ultimatekits.gui.GuiStyle;
import com.songoda.ultimatekits.gui.MenuContext;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;
import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * The drag-and-drop kit editor (feature spec 5.6). The admin's inventory is left alone: the
 * function bar is this menu's own bottom row, and the only thing the menu does to the admin's
 * items is let them move into the item area (design 6.1).
 *
 * <p>Nothing here is a {@code GuiItem}. A slot the admin can drop an item into must not carry a
 * click handler the core would run for whatever landed there, so every click goes through one
 * guarded router that decides by slot.
 */
public final class KitEditorGui {

    private static final String NAME = "Gui.Editor";

    public record Actions(@Nullable Consumer<Player> back,
                          Consumer<Player> toggleMode,
                          Consumer<Player> general,
                          Consumer<Player> selling,
                          Consumer<Player> guiOptions,
                          Consumer<Player> addCommand,
                          Consumer<Player> addMoney,
                          Consumer<Player> cloneKit,
                          Consumer<Player> toggleAnimation,
                          BiConsumer<Player, InventoryClickEvent> editItem,
                          Consumer<InventoryCloseEvent> onClosed) {}

    private final MenuContext context;

    public KitEditorGui(MenuContext context) {
        this.context = context;
    }

    /**
     * Builds the menu without showing it, so the caller can bind it to the session before the
     * admin can click anything.
     */
    public Gui build(Kit kit, EditorSession session, List<ItemStack> items, Actions actions) {
        Gui gui = new Gui(context.title("Gui.Editor.Title",
                new MiniMessagePlaceholder("kit", kit.displayName())), EditorLayout.ROWS);
        gui.setCancelClick(false);
        drawFrame(gui.getInventory(), kit, actions);
        redraw(gui.getInventory(), kit, session, items);
        gui.setOnTopClick(GuiStyle.guardEvent(NAME, event -> onTopClick(session, actions, event)));
        gui.setOnBottomClick(GuiStyle.guardEvent(NAME,
                event -> onBottomClick(gui.getInventory(), session, event)));
        gui.setOnGlobalDrag(GuiStyle.guardEvent(NAME, event -> {
            if (!mayDrag(session, event)) {
                event.setCancelled(true);
            }
        }));
        gui.setOnClose(GuiStyle.guardClose(NAME, actions.onClosed()));
        return gui;
    }

    /**
     * Redraws in place instead of showing a new menu: opening another inventory would close this
     * one, and closing the editor hands the item area back to the admin.
     */
    public void redraw(Inventory grid, Kit kit, EditorSession session, List<ItemStack> items) {
        drawButtons(grid, kit, session);
        drawGrid(grid, items);
    }

    private void drawFrame(Inventory grid, Kit kit, Actions actions) {
        GuiStyle style = context.style();
        for (int slot = 0; slot < 9; slot++) {
            grid.setItem(slot, style.backgroundPane());
        }
        for (int slot : EditorLayout.filledSlots()) {
            grid.setItem(slot, style.backgroundPane());
        }
        grid.setItem(EditorLayout.SLOT_INFO, infoBook(kit));
        grid.setItem(EditorLayout.SLOT_EXIT, style.exitButton());
        if (actions.back() != null) {
            grid.setItem(EditorLayout.SLOT_BACK, style.backButton());
        }
    }

    private void drawButtons(Inventory grid, Kit kit, EditorSession session) {
        grid.setItem(EditorLayout.SLOT_GENERAL, button(Material.REDSTONE_TORCH, "Gui.Editor.General Options"));
        grid.setItem(EditorLayout.SLOT_SELLING, button(Material.EMERALD, "Gui.Editor.Selling Options"));
        grid.setItem(EditorLayout.SLOT_GUI, button(Material.ITEM_FRAME, "Gui.Editor.Gui Options"));
        grid.setItem(EditorLayout.SLOT_FUNCTION_MODE, button(Material.PAPER, session.functionMode()
                ? "Gui.Editor.Switch To Item Moving" : "Gui.Editor.Switch To Item Editing"));
        grid.setItem(EditorLayout.SLOT_ADD_COMMAND, button(Material.WRITABLE_BOOK, "Gui.Editor.Add Command"));
        grid.setItem(EditorLayout.SLOT_ADD_MONEY, button(Material.SUNFLOWER, "Gui.Editor.Add Economy"));
        grid.setItem(EditorLayout.SLOT_CLONE, button(Material.SHEEP_SPAWN_EGG, "Gui.Editor.Clone Kit"));
        grid.setItem(EditorLayout.SLOT_ANIMATION, animationButton(kit));
    }

    private static void drawGrid(Inventory grid, List<ItemStack> items) {
        int[] slots = EditorLayout.itemSlots();
        for (int i = 0; i < slots.length; i++) {
            grid.setItem(slots[i], i < items.size() ? items.get(i) : null);
        }
    }

    private static void onTopClick(EditorSession session, Actions actions, InventoryClickEvent event) {
        if (!mayMove(session, event)) {
            event.setCancelled(true);
        }
        route(session, actions, event);
    }

    private static void route(EditorSession session, Actions actions, InventoryClickEvent event) {
        Player clicker = (Player) event.getWhoClicked();
        int slot = event.getRawSlot();
        if (EditorLayout.isItemSlot(slot)) {
            if (session.functionMode()) {
                actions.editItem().accept(clicker, event);
            }
            return;
        }
        button(actions, slot).ifPresent(action -> action.accept(clicker));
    }

    private static Optional<Consumer<Player>> button(Actions actions, int slot) {
        return switch (slot) {
            case EditorLayout.SLOT_EXIT -> Optional.of(Player::closeInventory);
            case EditorLayout.SLOT_BACK -> Optional.ofNullable(actions.back());
            case EditorLayout.SLOT_GENERAL -> Optional.of(actions.general());
            case EditorLayout.SLOT_SELLING -> Optional.of(actions.selling());
            case EditorLayout.SLOT_GUI -> Optional.of(actions.guiOptions());
            case EditorLayout.SLOT_FUNCTION_MODE -> Optional.of(actions.toggleMode());
            case EditorLayout.SLOT_ADD_COMMAND -> Optional.of(actions.addCommand());
            case EditorLayout.SLOT_ADD_MONEY -> Optional.of(actions.addMoney());
            case EditorLayout.SLOT_CLONE -> Optional.of(actions.cloneKit());
            case EditorLayout.SLOT_ANIMATION -> Optional.of(actions.toggleAnimation());
            default -> Optional.empty();
        };
    }

    private static boolean mayMove(EditorSession session, InventoryClickEvent event) {
        return !session.functionMode()
                && EditorLayout.isItemSlot(event.getRawSlot())
                && event.getAction() != InventoryAction.COLLECT_TO_CURSOR;
    }

    /**
     * The admin's own inventory stays theirs; only the two actions that would reach into this menu
     * are taken over, and a shift-click is re-aimed at the item area.
     */
    private static void onBottomClick(Inventory grid, EditorSession session, InventoryClickEvent event) {
        InventoryAction action = event.getAction();
        if (action != InventoryAction.COLLECT_TO_CURSOR && action != InventoryAction.MOVE_TO_OTHER_INVENTORY) {
            return;
        }
        event.setCancelled(true);
        if (action == InventoryAction.MOVE_TO_OTHER_INVENTORY && !session.functionMode()) {
            moveIntoGrid(grid, event);
        }
        ((Player) event.getWhoClicked()).updateInventory();
    }

    private static void moveIntoGrid(Inventory grid, InventoryClickEvent event) {
        ItemStack stack = event.getCurrentItem();
        if (stack == null || stack.getType().isAir()) {
            return;
        }
        int moved = EditorGrid.add(grid, stack);
        if (moved <= 0) {
            return;
        }
        if (moved >= stack.getAmount()) {
            event.setCurrentItem(null);
            return;
        }
        ItemStack left = stack.clone();
        left.setAmount(stack.getAmount() - moved);
        event.setCurrentItem(left);
    }

    private static boolean mayDrag(EditorSession session, InventoryDragEvent event) {
        int topSize = event.getView().getTopInventory().getSize();
        return event.getRawSlots().stream()
                .filter(slot -> slot < topSize)
                .allMatch(slot -> !session.functionMode() && EditorLayout.isItemSlot(slot));
    }

    private ItemStack button(Material material, String nameKey) {
        return context.style().button(material, nameKey);
    }

    private ItemStack infoBook(Kit kit) {
        return context.style().labelled(new ItemStack(Material.CHEST),
                context.texts().text("Gui.Editor.Info Name", new MiniMessagePlaceholder("kit", kit.displayName())),
                context.texts().lines("Gui.Editor.Info Lore", new MiniMessagePlaceholder("value", kit.key())));
    }

    private ItemStack animationButton(Kit kit) {
        return context.style().labelled(new ItemStack(Material.CHEST),
                context.texts().text("Gui.Editor.Animation"),
                List.of(context.texts().text("Gui.Editor.Animation Lore", new MiniMessagePlaceholder("value",
                        kit.animation().name().charAt(0)
                                + kit.animation().name().substring(1).toLowerCase(Locale.ROOT)))));
    }
}
