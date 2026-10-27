package com.songoda.ultimatekits.gui;

import com.songoda.core.compatibility.folia.SchedulerTask;
import com.songoda.core.compatibility.folia.SchedulerUtils;
import com.songoda.core.gui.ClickConsumer;
import com.songoda.core.gui.Gui;
import com.songoda.core.gui.GuiHolder;
import com.songoda.core.gui.GuiItem;
import com.songoda.core.gui.PaginatedGui;
import com.songoda.core.text.MiniMessagePlaceholder;
import com.songoda.ultimatekits.config.InterfaceSettingsView;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryInteractEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.IntFunction;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.IntStream;

/**
 * The shared look of the player menus: the glass border, the buttons every menu reuses and the
 * grid the content goes into.
 */
public final class GuiStyle {

    private static final Logger LOGGER = Logger.getLogger(GuiStyle.class.getName());

    private static final int COLUMNS = 9;
    private static final int MIN_ROWS = 3;
    private static final int MAX_ROWS = 6;
    private static final int REFRESH_TICKS = 20;
    private static final int NO_PAGE_INDICATOR = -1;
    private static final int PREVIOUS_PAGE_COLUMN = 3;
    private static final int NEXT_PAGE_COLUMN = 5;
    private static final String LEFT_ARROW =
            "http://textures.minecraft.net/texture/3ebf907494a935e955bfcadab81beafb90fb9be49c7026ba97d798d5f1a23";
    private static final String RIGHT_ARROW =
            "http://textures.minecraft.net/texture/1b6f1a25b6bc199946472aedb370522584ff6f4e83221e5946bd2e41b5ca13b";

    private static final List<Material> RAINBOW = List.of(
            Material.WHITE_STAINED_GLASS_PANE, Material.ORANGE_STAINED_GLASS_PANE,
            Material.MAGENTA_STAINED_GLASS_PANE, Material.LIGHT_BLUE_STAINED_GLASS_PANE,
            Material.YELLOW_STAINED_GLASS_PANE, Material.LIME_STAINED_GLASS_PANE,
            Material.PINK_STAINED_GLASS_PANE, Material.GRAY_STAINED_GLASS_PANE,
            Material.LIGHT_GRAY_STAINED_GLASS_PANE, Material.CYAN_STAINED_GLASS_PANE,
            Material.PURPLE_STAINED_GLASS_PANE, Material.BLUE_STAINED_GLASS_PANE,
            Material.BROWN_STAINED_GLASS_PANE, Material.GREEN_STAINED_GLASS_PANE,
            Material.RED_STAINED_GLASS_PANE, Material.BLACK_STAINED_GLASS_PANE);

    private final InterfaceSettingsView settings;
    private final Texts texts;
    private final ItemText itemText;
    private final BiConsumer<ItemStack, String> headTexture;
    private final Random random;

    public GuiStyle(InterfaceSettingsView settings, Texts texts, ItemText itemText,
                    BiConsumer<ItemStack, String> headTexture, Random random) {
        this.settings = settings;
        this.texts = texts;
        this.itemText = itemText;
        this.headTexture = headTexture;
        this.random = random;
    }

    public void applyBorder(Gui gui, int rows) {
        paint(gui::addItem, rows, settings.rainbowGlass());
    }

    public void applyBorder(PaginatedGui gui, int rows) {
        paint(gui::addStaticItem, rows, settings.rainbowGlass());
    }

    private void randomizeBorder(Gui gui, int rows) {
        if (settings.rainbowGlass()) {
            paint(gui::addItem, rows, true);
        }
    }

    private void randomizeBorder(PaginatedGui gui, int rows) {
        if (settings.rainbowGlass()) {
            paint(gui::addStaticItem, rows, true);
        }
    }

    /**
     * Design 6.8: one task per open menu, and the menu cancels it when it closes. Every menu shows
     * itself through this, so none of them can forget either half.
     */
    public void show(Plugin plugin, Gui gui, int rows, Player viewer) {
        SchedulerTask refresh = borderRefresh(plugin, viewer, () -> randomizeBorder(gui, rows));
        gui.setOnClose(event -> cancel(refresh));
        gui.show(viewer);
    }

    public void show(Plugin plugin, PaginatedGui gui, int rows, Player viewer) {
        SchedulerTask refresh = borderRefresh(plugin, viewer, () -> randomizeBorder(gui, rows));
        gui.setOnClose(event -> cancel(refresh));
        gui.show(viewer);
    }

    /**
     * A paged menu with its border, its paging buttons and the slots its content may use. The
     * page indicator is switched off: the buttons say which way there is more.
     */
    public PaginatedGui paginated(String menu, Component title, int rows, int[] pattern) {
        PaginatedGui gui = new PaginatedGui(title, rows);
        gui.setPageIndicatorSlot(NO_PAGE_INDICATOR);
        gui.setPreviousButtonSupplier(pagingButton(menu, this::previousPageButton));
        gui.setNextButtonSupplier(pagingButton(menu, this::nextPageButton));
        gui.setSlotPattern(pattern);
        applyBorder(gui, rows);
        return gui;
    }

    /**
     * Design 6.5 for the paging buttons. The core draws them from inside its own click handling,
     * where a handler cannot be wrapped and a throw would escape into Bukkit half-way through the
     * page change, so the failure is logged and the button left undrawn instead - the core puts
     * whatever this returns straight into the slot, and null clears it.
     */
    static Supplier<@Nullable ItemStack> pagingButton(String menu, Supplier<ItemStack> button) {
        return () -> {
            try {
                return button.get();
            } catch (RuntimeException e) {
                LOGGER.log(Level.SEVERE, e, () -> "Menu " + menu + " failed to draw a paging button");
                return null;
            }
        };
    }

    /**
     * {@code PaginatedGui} empties the two slots its paging buttons would use whenever a menu has
     * a single page, which leaves two holes in the bottom border. This puts the border back, after
     * the menu has drawn itself.
     */
    public void fillPagingGaps(PaginatedGui gui, int rows, int itemCount, int perPage) {
        if (settings.noBorders() || itemCount > perPage) {
            return;
        }
        Material background = settings.rainbowGlass() ? randomGlass() : settings.glassBackground();
        gui.addStaticItem(blank(background), PREVIOUS_PAGE_COLUMN, rows - 1);
        gui.addStaticItem(blank(background), NEXT_PAGE_COLUMN, rows - 1);
    }

    public static void cancel(@Nullable SchedulerTask task) {
        if (task != null) {
            SchedulerUtils.cancelTask(task);
        }
    }

    public Material exitButtonMaterial() {
        return settings.exitButton();
    }

    public Material buyButtonMaterial() {
        return settings.buyButton();
    }

    /**
     * The pane the editor pads its frame with; the same material the borders use.
     */
    public ItemStack backgroundPane() {
        return blank(settings.rainbowGlass() ? randomGlass() : settings.glassBackground());
    }

    public ItemStack randomGlassPane() {
        return blank(randomGlass());
    }

    public ItemStack exitButton() {
        return button(settings.exitButton(), "Gui.Shared.Exit");
    }

    public ItemStack backButton() {
        return arrowButton(LEFT_ARROW, "Gui.Shared.Back");
    }

    public ItemStack previousPageButton() {
        return arrowButton(LEFT_ARROW, "Gui.Shared.Previous Page");
    }

    public ItemStack nextPageButton() {
        return arrowButton(RIGHT_ARROW, "Gui.Shared.Next Page");
    }

    private ItemStack arrowButton(String texture, String nameKey) {
        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        headTexture.accept(head, texture);
        return labelled(head, texts.text(nameKey), List.of());
    }

    public ItemStack buyButton(String priceText, boolean free) {
        return labelled(new ItemStack(settings.buyButton()), texts.text("Gui.Preview.Buy Name"),
                List.of(free
                        ? texts.text("Gui.Preview.Buy Free Lore")
                        : texts.text("Gui.Preview.Buy Lore", new MiniMessagePlaceholder("price", priceText))));
    }

    public ItemStack button(Material material, String nameKey) {
        return labelled(new ItemStack(material), texts.text(nameKey), List.of());
    }

    public ItemStack blank(Material material) {
        return labelled(new ItemStack(material), "", List.of());
    }

    public ItemStack labelled(ItemStack item, String name, List<String> lore) {
        itemText.name(item, name);
        if (!lore.isEmpty()) {
            itemText.lore(item, lore);
        }
        return item;
    }

    /**
     * The slots a paginated menu may fill: the inner grid, or the whole grid when borders are
     * off, minus its buttons and minus the bottom row, which {@code PaginatedGui} keeps for the
     * paging buttons and drops from any pattern it is given.
     */
    public int[] contentSlots(int rows, int... reserved) {
        int firstRow = settings.noBorders() ? 0 : 1;
        int firstColumn = settings.noBorders() ? 0 : 1;
        int lastColumn = settings.noBorders() ? COLUMNS : COLUMNS - 1;
        List<Integer> slots = new ArrayList<>();
        for (int row = firstRow; row < rows - 1; row++) {
            for (int column = firstColumn; column < lastColumn; column++) {
                int slot = row * COLUMNS + column;
                if (IntStream.of(reserved).noneMatch(taken -> taken == slot)) {
                    slots.add(slot);
                }
            }
        }
        return slots.stream().mapToInt(Integer::intValue).toArray();
    }

    /**
     * The smallest menu the items fit into, or the largest one; a menu that has run out of rows
     * pages rather than dropping the items it cannot show.
     */
    public int rowsFor(int itemCount, IntFunction<int[]> slotsForRows) {
        int rows = MIN_ROWS;
        while (rows < MAX_ROWS && itemCount > slotsForRows.apply(rows).length) {
            rows++;
        }
        return rows;
    }

    /**
     * Design 6.5: a menu that throws mid-click closes instead of leaving the player looking at a
     * half-updated inventory, and the language key names the menu in the log.
     */
    public static ClickConsumer<InventoryClickEvent, GuiHolder, GuiItem> guard(
            String menu, ClickConsumer<InventoryClickEvent, GuiHolder, GuiItem> handler) {
        return (event, holder, item) -> {
            try {
                handler.accept(event, holder, item);
            } catch (RuntimeException e) {
                LOGGER.log(Level.SEVERE, e, () -> "Menu " + menu + " failed to handle a click from "
                        + event.getWhoClicked().getName());
                event.getWhoClicked().closeInventory();
            }
        };
    }

    /**
     * The common shape: a button that does one thing to whoever clicked it.
     */
    public static ClickConsumer<InventoryClickEvent, GuiHolder, GuiItem> click(String menu, Consumer<Player> action) {
        return guard(menu, (event, holder, item) -> action.accept((Player) event.getWhoClicked()));
    }

    /**
     * The same protection for the hooks the core calls with the raw event, which is where the
     * editor decides what a click may do; a throw there would otherwise be swallowed by Bukkit and
     * leave the menu half-updated.
     */
    public static <E extends InventoryInteractEvent> Consumer<E> guardEvent(String menu, Consumer<E> handler) {
        return event -> {
            try {
                handler.accept(event);
            } catch (RuntimeException e) {
                LOGGER.log(Level.SEVERE, e, () -> "Menu " + menu + " failed to handle an interaction from "
                        + event.getWhoClicked().getName());
                event.setCancelled(true);
                event.getWhoClicked().closeInventory();
            }
        };
    }

    /**
     * A close handler that throws would strand whatever the menu was holding, so the failure is
     * logged rather than passed to Bukkit, which would only print it.
     */
    public static Consumer<InventoryCloseEvent> guardClose(String menu, Consumer<InventoryCloseEvent> handler) {
        return event -> {
            try {
                handler.accept(event);
            } catch (RuntimeException e) {
                LOGGER.log(Level.SEVERE, e, () -> "Menu " + menu + " failed to close cleanly for "
                        + event.getPlayer().getName());
            }
        };
    }

    private @Nullable SchedulerTask borderRefresh(Plugin plugin, Player viewer, Runnable refresh) {
        if (settings.noBorders() || !settings.rainbowGlass()) {
            return null;
        }
        return SchedulerUtils.runEntityTaskTimer(plugin, viewer, refresh, REFRESH_TICKS, REFRESH_TICKS);
    }

    private void paint(SlotPainter painter, int rows, boolean rainbow) {
        if (settings.noBorders()) {
            return;
        }
        Material background = rainbow ? randomGlass() : settings.glassBackground();
        Material edge = rainbow ? randomGlass() : settings.glassEdge();
        Material corner = rainbow ? randomGlass() : settings.glassCorner();
        for (int row = 0; row < rows; row++) {
            for (int column = 0; column < COLUMNS; column++) {
                if (isBorder(column, row, rows)) {
                    painter.place(blank(materialAt(column, row, rows, background, edge, corner)), column, row);
                }
            }
        }
    }

    private static Material materialAt(int column, int row, int rows,
                                       Material background, Material edge, Material corner) {
        if (isCorner(column, row, rows)) {
            return corner;
        }
        return isNextToCorner(column, row, rows) ? edge : background;
    }

    private static boolean isBorder(int column, int row, int rows) {
        return row == 0 || row == rows - 1 || column == 0 || column == COLUMNS - 1;
    }

    private static boolean isCorner(int column, int row, int rows) {
        return (column == 0 || column == COLUMNS - 1) && (row == 0 || row == rows - 1);
    }

    private static boolean isNextToCorner(int column, int row, int rows) {
        boolean onTopOrBottom = row == 0 || row == rows - 1;
        boolean onLeftOrRight = column == 0 || column == COLUMNS - 1;
        return (onTopOrBottom && (column == 1 || column == COLUMNS - 2))
                || (onLeftOrRight && (row == 1 || row == rows - 2));
    }

    private Material randomGlass() {
        return RAINBOW.get(random.nextInt(RAINBOW.size()));
    }

    private interface SlotPainter {

        void place(ItemStack item, int column, int row);
    }
}
