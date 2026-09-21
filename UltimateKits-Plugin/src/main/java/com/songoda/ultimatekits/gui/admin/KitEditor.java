package com.songoda.ultimatekits.gui.admin;

import com.songoda.core.vortexcore.gui.Gui;
import com.songoda.core.vortexcore.text.MiniMessagePlaceholder;
import com.songoda.core.vortexcore.text.lang.Lang;
import com.songoda.ultimatekits.api.kit.Kit;
import com.songoda.ultimatekits.api.kit.KitAnimation;
import com.songoda.ultimatekits.api.kit.KitItem;
import com.songoda.ultimatekits.api.kit.RewardOptions;
import com.songoda.ultimatekits.category.CategoryManager;
import com.songoda.ultimatekits.economy.Economy;
import com.songoda.ultimatekits.gui.MenuContext;
import com.songoda.ultimatekits.gui.Prompts;
import com.songoda.ultimatekits.kit.KitCreationException;
import com.songoda.ultimatekits.kit.KitDefinition;
import com.songoda.ultimatekits.kit.KitManagerImpl;
import com.songoda.ultimatekits.kit.KitNames;
import com.songoda.ultimatekits.listener.SessionCleanup;
import com.songoda.ultimatekits.reward.InventorySpace;
import net.vortexdevelopment.vinject.annotation.component.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;
import java.util.logging.Logger;

/**
 * The kit editor's own rules: when the kit is saved, what a click changes and what happens to the
 * items in the item area. The menu itself only draws, and the option menus behind its function bar
 * are {@link KitOptionsMenus}.
 *
 * <p>Design 6.1 in one sentence: the admin's inventory is never saved, cleared or replaced, and
 * whatever is in the item area goes back to the admin on every way out of the editor, including
 * the one the plugin did not choose.
 */
@Component
public final class KitEditor implements SessionCleanup {

    private static final Logger LOGGER = Logger.getLogger(KitEditor.class.getName());

    private final KitManagerImpl kits;
    private final Economy economy;
    private final EditorSessions sessions;
    private final EditorPrompts dialogs;
    private final EditorItemLore markers;
    private final KitEditorGui editorGui;
    private final KitOptionsMenus options;

    public KitEditor(MenuContext context, KitManagerImpl kits, CategoryManager categories,
                     Economy economy, Prompts prompts, EditorSessions sessions) {
        this.kits = kits;
        this.economy = economy;
        this.sessions = sessions;
        this.dialogs = new EditorPrompts(kits, prompts, sessions);
        this.markers = new EditorItemLore(context.plugin(), economy, context.texts(), context.itemText());
        this.editorGui = new KitEditorGui(context);
        this.options = new KitOptionsMenus(context, kits, categories, economy, dialogs,
                (admin, kitKey, back) -> open(admin, kitKey, back, false));
    }

    public void open(Player admin, Kit kit, @Nullable Consumer<Player> back) {
        open(admin, kit.key(), back, false);
    }

    /**
     * The core closes every open menu before {@code onPluginDisable} runs, so an editor that is on
     * screen has already handed its items back through {@link #onClosed}. This is for a session
     * that somehow outlived that.
     */
    public void closeAll() {
        for (EditorSession session : sessions.all()) {
            sessions.end(session.adminId());
            session.grid().ifPresent(grid -> finish(Bukkit.getPlayer(session.adminId()), session, grid));
        }
    }

    @Override
    public void onSessionEnd(UUID playerId) {
        dialogs.cancel(playerId);
        sessions.get(playerId).ifPresent(session -> {
            sessions.end(playerId);
            session.grid().ifPresent(grid -> finish(Bukkit.getPlayer(playerId), session, grid));
        });
    }

    /**
     * The admin's screen is cleared before the session exists, so the menu that is going away
     * finishes against its own inventory instead of ending the one about to be shown; and the new
     * session knows its inventory before the admin can click anything in it.
     */
    private void open(Player admin, String kitKey, @Nullable Consumer<Player> back, boolean functionMode) {
        dialogs.closeQuietly(admin);
        KitDefinition kit = dialogs.definition(admin, kitKey);
        if (kit == null) {
            return;
        }
        EditorSession session = sessions.start(admin.getUniqueId(), kitKey);
        if (functionMode) {
            session.toggleFunctionMode();
        }
        session.layOut(kit.items());
        Gui gui = editorGui.build(kit, session, gridItems(session), actions(kitKey, back));
        session.attach(gui.getInventory());
        gui.show(admin);
    }

    private KitEditorGui.Actions actions(String kitKey, @Nullable Consumer<Player> back) {
        return new KitEditorGui.Actions(back,
                admin -> toggleMode(admin, kitKey),
                admin -> options.openGeneral(admin, kitKey, back),
                admin -> options.openSelling(admin, kitKey, back),
                admin -> options.openAppearance(admin, kitKey, back),
                admin -> addCommand(admin, kitKey, back),
                admin -> addMoney(admin, kitKey, back),
                admin -> cloneKit(admin, kitKey, back),
                admin -> toggleAnimation(admin, kitKey),
                (admin, event) -> editItem(admin, kitKey, event, back),
                this::onClosed);
    }

    private List<ItemStack> gridItems(EditorSession session) {
        return session.drawn().stream()
                .map(reward -> markers.decorate(reward, session.functionMode()))
                .toList();
    }

    // -- the editor itself ------------------------------------------------------------------

    private void toggleMode(Player admin, String kitKey) {
        onOpenEditor(admin, kitKey, (session, kit) -> {
            session.toggleFunctionMode();
            redraw(session, kit);
        });
    }

    private void toggleAnimation(Player admin, String kitKey) {
        onOpenEditor(admin, kitKey, (session, kit) -> {
            kit.setAnimation(kit.animation() == KitAnimation.NONE ? KitAnimation.ROULETTE : KitAnimation.NONE);
            kits.save(kit);
            redraw(session, kit);
        });
    }

    /**
     * Every function-bar action saves first, so the kit on disk always matches the grid the admin
     * is looking at; in function mode the grid is a locked copy and the kit is already the truth.
     */
    private void onOpenEditor(Player admin, String kitKey, BiConsumer<EditorSession, KitDefinition> action) {
        EditorSession session = sessions.get(admin.getUniqueId()).orElse(null);
        KitDefinition kit = dialogs.definition(admin, kitKey);
        if (session == null || kit == null) {
            return;
        }
        if (!session.functionMode()) {
            saveFromGrid(session, kit);
        }
        action.accept(session, kit);
    }

    private void editItem(Player admin, String kitKey, InventoryClickEvent event,
                          @Nullable Consumer<Player> back) {
        Target target = clicked(admin, event);
        if (target == null) {
            return;
        }
        ClickType click = event.getClick();
        if (click == ClickType.SHIFT_LEFT || click == ClickType.SHIFT_RIGHT) {
            changeChance(admin, kitKey, target, click == ClickType.SHIFT_LEFT);
            return;
        }
        if (click == ClickType.MIDDLE) {
            promptOption(admin, kitKey, target, back, "Prompts.Item Display Name",
                    answer -> options -> new RewardOptions(options.chancePercent(), options.displayItem(),
                            Optional.of(answer), options.displayLore()));
            return;
        }
        if (event.isRightClick()) {
            promptOption(admin, kitKey, target, back, "Prompts.Item Display Lore",
                    answer -> options -> new RewardOptions(options.chancePercent(), options.displayItem(),
                            options.displayName(), Optional.of(answer)));
            return;
        }
        if (event.isLeftClick()) {
            promptDisplayItem(admin, kitKey, target, back);
        }
    }

    private @Nullable Target clicked(Player admin, InventoryClickEvent event) {
        int index = EditorLayout.indexOfItemSlot(event.getRawSlot());
        List<KitItem> drawn = sessions.get(admin.getUniqueId())
                .filter(EditorSession::functionMode)
                .map(EditorSession::drawn)
                .orElse(List.of());
        if (index < 0 || index >= drawn.size()) {
            return null;
        }
        return new Target(index, drawn.get(index));
    }

    private void changeChance(Player admin, String kitKey, Target target, boolean raise) {
        changeOptions(kitKey, target, options -> new RewardOptions(
                raise ? EditorItemLore.raiseChance(options) : EditorItemLore.lowerChance(options),
                options.displayItem(), options.displayName(), options.displayLore()));
        KitDefinition kit = dialogs.definition(admin, kitKey);
        if (kit == null) {
            return;
        }
        sessions.get(admin.getUniqueId()).ifPresent(session -> redraw(session, kit));
    }

    private void promptDisplayItem(Player admin, String kitKey, Target target, @Nullable Consumer<Player> back) {
        dialogs.ask(admin, "Prompts.Item Display Material", (player, answer) -> {
            Material material = Material.matchMaterial(answer);
            if (material == null) {
                Lang.send(player, "Commands.Unknown Material", new MiniMessagePlaceholder("value", answer));
            } else {
                changeOptions(kitKey, target, options -> new RewardOptions(options.chancePercent(),
                        Optional.of(new ItemStack(material)), options.displayName(), options.displayLore()));
            }
            open(player, kitKey, back, true);
        }, player -> open(player, kitKey, back, true));
    }

    private void promptOption(Player admin, String kitKey, Target target, @Nullable Consumer<Player> back,
                              String promptKey, ChangeFor change) {
        dialogs.ask(admin, promptKey, (player, answer) -> {
            changeOptions(kitKey, target, change.of(answer));
            open(player, kitKey, back, true);
        }, player -> open(player, kitKey, back, true));
    }

    private void addCommand(Player admin, String kitKey, @Nullable Consumer<Player> back) {
        dialogs.ask(admin, "Prompts.Kit Command", (player, answer) -> {
            String command = answer.startsWith("/") ? answer.substring(1) : answer;
            if (append(kitKey, new KitItem.CommandReward(command, RewardOptions.defaults()))) {
                Lang.send(player, "Commands.Command Added", new MiniMessagePlaceholder("value", command));
            } else {
                Lang.send(player, "Commands.Kit Full");
            }
            open(player, kitKey, back, false);
        }, player -> open(player, kitKey, back, false));
    }

    private void addMoney(Player admin, String kitKey, @Nullable Consumer<Player> back) {
        dialogs.askNumber(admin, "Prompts.Kit Money", (player, amount) -> {
            if (amount.signum() <= 0) {
                Lang.send(player, "Commands.Not A Positive Number",
                        new MiniMessagePlaceholder("value", amount.toPlainString()));
            } else if (append(kitKey, new KitItem.MoneyReward(amount, RewardOptions.defaults()))) {
                Lang.send(player, "Commands.Money Added",
                        new MiniMessagePlaceholder("amount", economy.format(amount)));
            } else {
                Lang.send(player, "Commands.Kit Full");
            }
            open(player, kitKey, back, false);
        }, player -> open(player, kitKey, back, false));
    }

    /**
     * A kit that disappeared while the admin was typing takes the same route as every other
     * missing kit: reopening it is what reports it.
     */
    private void cloneKit(Player admin, String kitKey, @Nullable Consumer<Player> back) {
        dialogs.ask(admin, "Prompts.Kit Clone Name", (player, answer) ->
                        kits.getDefinition(kitKey).ifPresentOrElse(
                                source -> cloneInto(player, source, answer, back),
                                () -> open(player, kitKey, back, false)),
                player -> open(player, kitKey, back, false));
    }

    private void cloneInto(Player admin, KitDefinition source, String name, @Nullable Consumer<Player> back) {
        try {
            Kit clone = kits.createKit(KitNames.normalizeKey(name), copy -> copy(source, copy));
            Lang.send(admin, "Commands.Kit Cloned", new MiniMessagePlaceholder("kit", clone.displayName()));
            open(admin, clone.key(), back, false);
        } catch (KitCreationException e) {
            Lang.send(admin, e.messageKey(), new MiniMessagePlaceholder("value", name));
            open(admin, source.key(), back, false);
        }
    }

    private static void copy(KitDefinition source, KitDefinition clone) {
        source.title().ifPresent(clone::setTitle);
        clone.setDelaySeconds(source.delaySeconds());
        source.price().ifPresent(clone::setPrice);
        source.link().ifPresent(clone::setLink);
        clone.setHidden(source.hidden());
        source.displayItem().ifPresent(clone::setDisplayItem);
        source.categoryKey().ifPresent(clone::setCategoryKey);
        clone.setAnimation(source.animation());
        clone.setItems(source.items());
    }

    // -- closing ----------------------------------------------------------------------------

    /**
     * Only the session that is showing this very inventory is ended by it. A close event that
     * arrives for a menu the admin has already moved on from must not end the one on screen.
     */
    void onClosed(InventoryCloseEvent event) {
        Player admin = (Player) event.getPlayer();
        sessions.get(admin.getUniqueId())
                .filter(session -> session.isGrid(event.getInventory()))
                .ifPresent(session -> {
                    sessions.end(admin.getUniqueId());
                    finish(admin, session, event.getInventory());
                });
    }

    /**
     * Saves what the admin built and gives the item area back. In function mode the grid holds
     * decorated copies rather than the rewards themselves, so the kit is the source there and the
     * grid is rewritten from it before anything is handed over.
     */
    private void finish(@Nullable Player admin, EditorSession session, Inventory grid) {
        KitDefinition kit = kits.getDefinition(session.kitKey()).orElse(null);
        try {
            persist(session, kit, grid);
        } finally {
            handBack(admin, session.takeItemsFromGrid(grid, markers), session.kitKey());
        }
        if (admin != null && kit != null && !session.reopening()) {
            Lang.send(admin, "Commands.Kit Saved", new MiniMessagePlaceholder("kit", kit.displayName()));
        }
    }

    private void persist(EditorSession session, @Nullable KitDefinition kit, Inventory grid) {
        if (kit == null) {
            return;
        }
        if (session.functionMode()) {
            drawPlain(grid, session);
            return;
        }
        saveFromGrid(session, kit);
    }

    /**
     * The admin is only missing when the editor outlived them, which the plugin cannot undo: the
     * items were copied into the kit, so the log says whose they were and which kit has them.
     */
    private static void handBack(@Nullable Player admin, List<ItemStack> items, String kitKey) {
        if (admin == null) {
            LOGGER.warning(() -> "Closed an editor for kit " + kitKey
                    + " whose admin is offline; " + items.size() + " stack(s) stayed in the kit only.");
            return;
        }
        items.forEach(item -> InventorySpace.give(admin, item));
    }

    private void drawPlain(Inventory grid, EditorSession session) {
        int[] slots = EditorLayout.itemSlots();
        List<KitItem> rewards = session.drawn();
        for (int i = 0; i < slots.length; i++) {
            grid.setItem(slots[i], i < rewards.size() ? markers.decorate(rewards.get(i), false) : null);
        }
    }

    private void redraw(EditorSession session, KitDefinition kit) {
        session.layOut(kit.items());
        session.grid().ifPresent(grid -> editorGui.redraw(grid, kit, session, gridItems(session)));
    }

    private void saveFromGrid(EditorSession session, KitDefinition kit) {
        session.grid().ifPresent(grid -> {
            kit.setItems(session.toKitItems(grid, markers));
            kits.save(kit);
        });
    }

    /**
     * Refuses once the item area is full, because the editor only draws what fits: a reward added
     * beyond that would never appear, and the next save from the grid would write it back out
     * again.
     */
    boolean append(String kitKey, KitItem reward) {
        KitDefinition kit = kits.getDefinition(kitKey).orElse(null);
        if (kit == null || kit.items().size() >= EditorLayout.itemSlots().length) {
            return false;
        }
        List<KitItem> rewards = new ArrayList<>(kit.items());
        rewards.add(reward);
        kit.setItems(rewards);
        kits.save(kit);
        return true;
    }

    /**
     * The reward is found again by what it is, falling back on where it was; a prompt closes the
     * editor, so the admin can rearrange the item area before the answer arrives.
     */
    private void changeOptions(String kitKey, Target target, UnaryOperator<RewardOptions> change) {
        kits.update(kitKey, kit -> {
            List<KitItem> rewards = new ArrayList<>(kit.items());
            int at = EditorSession.indexOf(rewards, target.index(), target.reward());
            if (at < 0) {
                return;
            }
            KitItem reward = rewards.get(at);
            rewards.set(at, EditorSession.withOptions(reward, change.apply(reward.options())));
            kit.setItems(rewards);
        });
    }

    private interface ChangeFor {

        UnaryOperator<RewardOptions> of(String answer);
    }

    /**
     * The reward a function-mode click was aimed at: what it was, and where it was at the time.
     */
    private record Target(int index, KitItem reward) {}
}
