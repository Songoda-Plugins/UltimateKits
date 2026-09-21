package com.songoda.ultimatekits.gui.admin;

import com.songoda.core.vortexcore.gui.Gui;
import com.songoda.core.vortexcore.text.MiniMessagePlaceholder;
import com.songoda.core.vortexcore.text.lang.Lang;
import com.songoda.ultimatekits.api.kit.Kit;
import com.songoda.ultimatekits.api.kit.KitAnimation;
import com.songoda.ultimatekits.api.kit.KitCategory;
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

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;
import java.util.logging.Logger;

/**
 * Everything the kit editor and its option menus do. The menus themselves only draw; the rules -
 * when the kit is saved, what a click changes and what happens to the items in the item area -
 * live here.
 *
 * <p>Design 6.1 in one sentence: the admin's inventory is never saved, cleared or replaced, and
 * whatever is in the item area goes back to the admin on every way out of the editor, including
 * the one the plugin did not choose.
 */
@Component
public final class KitEditor implements SessionCleanup {

    private static final Logger LOGGER = Logger.getLogger(KitEditor.class.getName());

    private final MenuContext context;
    private final KitManagerImpl kits;
    private final CategoryManager categories;
    private final Economy economy;
    private final Prompts prompts;
    private final EditorSessions sessions;
    private final EditorItemLore markers;
    private final KitEditorGui editorGui;
    private final GeneralOptionsGui generalGui;
    private final SellingOptionsGui sellingGui;
    private final GuiOptionsGui guiOptionsGui;

    public KitEditor(MenuContext context, KitManagerImpl kits, CategoryManager categories,
                     Economy economy, Prompts prompts, EditorSessions sessions) {
        this.context = context;
        this.kits = kits;
        this.categories = categories;
        this.economy = economy;
        this.prompts = prompts;
        this.sessions = sessions;
        this.markers = new EditorItemLore(context.plugin(), economy, context.texts(), context.itemText());
        this.editorGui = new KitEditorGui(context);
        this.generalGui = new GeneralOptionsGui(context);
        this.sellingGui = new SellingOptionsGui(context);
        this.guiOptionsGui = new GuiOptionsGui(context);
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
        prompts.cancel(playerId);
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
        closeQuietly(admin);
        KitDefinition kit = definition(admin, kitKey);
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
                admin -> openGeneralOptions(admin, kitKey, back),
                admin -> openSellingOptions(admin, kitKey, back),
                admin -> openGuiOptions(admin, kitKey, back),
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
        KitDefinition kit = definition(admin, kitKey);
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
        KitDefinition kit = definition(admin, kitKey);
        if (kit == null) {
            return;
        }
        sessions.get(admin.getUniqueId()).ifPresent(session -> redraw(session, kit));
    }

    private void promptDisplayItem(Player admin, String kitKey, Target target, @Nullable Consumer<Player> back) {
        ask(admin, "Prompts.Item Display Material", (player, answer) -> {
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
        ask(admin, promptKey, (player, answer) -> {
            changeOptions(kitKey, target, change.of(answer));
            open(player, kitKey, back, true);
        }, player -> open(player, kitKey, back, true));
    }

    private void addCommand(Player admin, String kitKey, @Nullable Consumer<Player> back) {
        ask(admin, "Prompts.Kit Command", (player, answer) -> {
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
        askNumber(admin, "Prompts.Kit Money", (player, amount) -> {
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
        ask(admin, "Prompts.Kit Clone Name", (player, answer) ->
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
        for (ItemStack item : items) {
            for (ItemStack left : admin.getInventory().addItem(item).values()) {
                admin.getWorld().dropItemNaturally(admin.getLocation(), left);
            }
        }
    }

    private void drawPlain(Inventory grid, EditorSession session) {
        int[] slots = EditorLayout.itemSlots();
        List<KitItem> rewards = session.drawn();
        for (int i = 0; i < slots.length; i++) {
            grid.setItem(slots[i], i < rewards.size() ? markers.decorate(rewards.get(i), false) : null);
        }
    }

    // -- option menus -----------------------------------------------------------------------

    private void openGeneralOptions(Player admin, String kitKey, @Nullable Consumer<Player> back) {
        admin.closeInventory();
        KitDefinition kit = definition(admin, kitKey);
        if (kit == null) {
            return;
        }
        generalGui.open(admin, kit, delayText(kit), categoryText(kit),
                viewer -> open(viewer, kitKey, back, false),
                viewer -> promptDelay(viewer, kitKey, back),
                viewer -> promptCategory(viewer, kitKey, back),
                viewer -> clearCategory(viewer, kitKey, back),
                viewer -> promptDestroy(viewer, kitKey, back));
    }

    private void promptDelay(Player admin, String kitKey, @Nullable Consumer<Player> back) {
        askNumber(admin, "Prompts.Kit Delay", (player, seconds) -> {
            withKit(kitKey, kit -> kit.setDelaySeconds(seconds.longValue()));
            openGeneralOptions(player, kitKey, back);
        }, player -> openGeneralOptions(player, kitKey, back));
    }

    private void promptCategory(Player admin, String kitKey, @Nullable Consumer<Player> back) {
        ask(admin, "Prompts.Kit Category", (player, answer) -> {
            Optional<KitCategory> category = categories.findByDisplayName(answer);
            if (category.isEmpty()) {
                Lang.send(player, "Commands.Unknown Category");
            } else {
                withKit(kitKey, kit -> kit.setCategoryKey(category.get().key()));
                Lang.send(player, "Commands.Category Assigned",
                        new MiniMessagePlaceholder("kit", displayName(kitKey)),
                        new MiniMessagePlaceholder("value", category.get().displayName()));
            }
            openGeneralOptions(player, kitKey, back);
        }, player -> openGeneralOptions(player, kitKey, back));
    }

    private void clearCategory(Player admin, String kitKey, @Nullable Consumer<Player> back) {
        withKit(kitKey, KitDefinition::clearCategory);
        Lang.send(admin, "Commands.Category Cleared", new MiniMessagePlaceholder("kit", displayName(kitKey)));
        openGeneralOptions(admin, kitKey, back);
    }

    private void promptDestroy(Player admin, String kitKey, @Nullable Consumer<Player> back) {
        ask(admin, "Prompts.Kit Destroy", new MiniMessagePlaceholder("kit", kitKey), (player, answer) -> {
            if (!answer.equals(kitKey)) {
                Lang.send(player, "Commands.Kit Not Destroyed");
                openGeneralOptions(player, kitKey, back);
                return;
            }
            kits.deleteKit(kitKey);
            Lang.send(player, "Commands.Kit Destroyed");
        }, player -> openGeneralOptions(player, kitKey, back));
    }

    private void openSellingOptions(Player admin, String kitKey, @Nullable Consumer<Player> back) {
        closeQuietly(admin);
        KitDefinition kit = definition(admin, kitKey);
        if (kit == null) {
            return;
        }
        sellingGui.open(admin, kit, kit.link().orElseGet(this::unset),
                kit.price().map(economy::format).orElseGet(this::unset),
                viewer -> open(viewer, kitKey, back, false),
                viewer -> clearSale(viewer, kitKey, back),
                viewer -> promptLink(viewer, kitKey, back),
                viewer -> promptPrice(viewer, kitKey, back));
    }

    private void clearSale(Player admin, String kitKey, @Nullable Consumer<Player> back) {
        withKit(kitKey, KitDefinition::clearSale);
        openSellingOptions(admin, kitKey, back);
    }

    private void promptLink(Player admin, String kitKey, @Nullable Consumer<Player> back) {
        ask(admin, "Prompts.Kit Link", (player, answer) -> {
            boolean hadPrice = kits.getDefinition(kitKey).flatMap(KitDefinition::price).isPresent();
            withKit(kitKey, kit -> kit.setLink(answer));
            if (hadPrice) {
                Lang.send(player, "Commands.Link Replaces Price");
            }
            openSellingOptions(player, kitKey, back);
        }, player -> openSellingOptions(player, kitKey, back));
    }

    private void promptPrice(Player admin, String kitKey, @Nullable Consumer<Player> back) {
        if (!economy.isAvailable()) {
            Lang.send(admin, "Commands.No Economy Plugin");
            return;
        }
        askNumber(admin, "Prompts.Kit Price", (player, amount) -> {
            if (amount.signum() <= 0) {
                Lang.send(player, "Commands.Not A Positive Number",
                        new MiniMessagePlaceholder("value", amount.toPlainString()));
                openSellingOptions(player, kitKey, back);
                return;
            }
            boolean hadLink = kits.getDefinition(kitKey).flatMap(KitDefinition::link).isPresent();
            withKit(kitKey, kit -> kit.setPrice(amount));
            if (hadLink) {
                Lang.send(player, "Commands.Price Replaces Link");
            }
            openSellingOptions(player, kitKey, back);
        }, player -> openSellingOptions(player, kitKey, back));
    }

    private void openGuiOptions(Player admin, String kitKey, @Nullable Consumer<Player> back) {
        closeQuietly(admin);
        KitDefinition kit = definition(admin, kitKey);
        if (kit == null) {
            return;
        }
        guiOptionsGui.open(admin, kit, kit.title().orElseGet(this::unset),
                viewer -> open(viewer, kitKey, back, false),
                viewer -> promptTitle(viewer, kitKey, back),
                viewer -> resetTitle(viewer, kitKey, back),
                viewer -> setDisplayItem(viewer, kitKey, back),
                viewer -> removeDisplayItem(viewer, kitKey, back),
                viewer -> toggleHidden(viewer, kitKey, back));
    }

    private void promptTitle(Player admin, String kitKey, @Nullable Consumer<Player> back) {
        ask(admin, "Prompts.Kit Title", (player, answer) -> {
            withKit(kitKey, kit -> kit.setTitle(answer));
            Lang.send(player, "Commands.Title Set", new MiniMessagePlaceholder("value", answer),
                    new MiniMessagePlaceholder("kit", displayName(kitKey)));
            openGuiOptions(player, kitKey, back);
        }, player -> openGuiOptions(player, kitKey, back));
    }

    private void resetTitle(Player admin, String kitKey, @Nullable Consumer<Player> back) {
        withKit(kitKey, KitDefinition::clearTitle);
        Lang.send(admin, "Commands.Title Reset", new MiniMessagePlaceholder("kit", displayName(kitKey)));
        openGuiOptions(admin, kitKey, back);
    }

    private void setDisplayItem(Player admin, String kitKey, @Nullable Consumer<Player> back) {
        ItemStack hand = admin.getInventory().getItemInMainHand();
        if (hand.getType().isAir()) {
            Lang.send(admin, "Commands.Must Hold Item");
            return;
        }
        withKit(kitKey, kit -> kit.setDisplayItem(hand.clone()));
        Lang.send(admin, "Commands.Display Item Set", new MiniMessagePlaceholder("kit", displayName(kitKey)));
        openGuiOptions(admin, kitKey, back);
    }

    private void removeDisplayItem(Player admin, String kitKey, @Nullable Consumer<Player> back) {
        withKit(kitKey, KitDefinition::clearDisplayItem);
        Lang.send(admin, "Commands.Display Item Reset", new MiniMessagePlaceholder("kit", displayName(kitKey)));
        openGuiOptions(admin, kitKey, back);
    }

    private void toggleHidden(Player admin, String kitKey, @Nullable Consumer<Player> back) {
        withKit(kitKey, kit -> kit.setHidden(!kit.hidden()));
        openGuiOptions(admin, kitKey, back);
    }

    // -- shared -----------------------------------------------------------------------------

    /**
     * A prompt outlives the tick it was asked in, so only the admin's id is kept and the player is
     * looked up again when the answer arrives (design 6.5).
     */
    private void ask(Player admin, String promptKey, BiConsumer<Player, String> onAnswer,
                     Consumer<Player> onCancel) {
        UUID adminId = admin.getUniqueId();
        closeQuietly(admin);
        prompts.ask(admin, promptKey, answer -> later(adminId, player -> onAnswer.accept(player, answer)),
                () -> later(adminId, onCancel));
    }

    private void ask(Player admin, String promptKey, MiniMessagePlaceholder placeholder,
                     BiConsumer<Player, String> onAnswer, Consumer<Player> onCancel) {
        UUID adminId = admin.getUniqueId();
        closeQuietly(admin);
        prompts.ask(admin, promptKey, placeholder,
                answer -> later(adminId, player -> onAnswer.accept(player, answer)),
                () -> later(adminId, onCancel));
    }

    private void askNumber(Player admin, String promptKey, BiConsumer<Player, BigDecimal> onAnswer,
                           Consumer<Player> onCancel) {
        UUID adminId = admin.getUniqueId();
        closeQuietly(admin);
        prompts.askNumber(admin, promptKey, amount -> later(adminId, player -> onAnswer.accept(player, amount)),
                () -> later(adminId, onCancel));
    }

    /**
     * An answer arrives with the admin's screen already cleared: anything they opened while typing
     * saves and hands its items back first, so what the answer adds is not overwritten a moment
     * later by a menu that was drawn before it.
     */
    private void later(UUID adminId, Consumer<Player> action) {
        Player player = Bukkit.getPlayer(adminId);
        if (player == null) {
            return;
        }
        closeQuietly(player);
        action.accept(player);
    }

    /**
     * Closes a menu the plugin is about to replace. The session still saves and hands its items
     * back; it just does not tell the admin they finished editing, because they did not.
     */
    private void closeQuietly(Player admin) {
        sessions.get(admin.getUniqueId()).ifPresent(EditorSession::markReopening);
        admin.closeInventory();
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
        withKit(kitKey, kit -> {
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

    private void withKit(String kitKey, Consumer<KitDefinition> change) {
        kits.getDefinition(kitKey).ifPresent(kit -> {
            change.accept(kit);
            kits.save(kit);
        });
    }

    private @Nullable KitDefinition definition(Player admin, String kitKey) {
        KitDefinition kit = kits.getDefinition(kitKey).orElse(null);
        if (kit == null) {
            closeQuietly(admin);
            Lang.send(admin, "Commands.Unknown Kit", new MiniMessagePlaceholder("kit", kitKey));
        }
        return kit;
    }

    private String displayName(String kitKey) {
        return kits.getKit(kitKey).map(Kit::displayName).orElse(kitKey);
    }

    private String delayText(KitDefinition kit) {
        return kit.delaySeconds() > 0
                ? context.texts().time(kit.delaySeconds())
                : String.valueOf(kit.delaySeconds());
    }

    private String categoryText(KitDefinition kit) {
        return kits.categoryOf(kit).map(KitCategory::displayName).orElseGet(this::unset);
    }

    private String unset() {
        return context.texts().text("Gui.Editor.Unset");
    }

    private interface ChangeFor {

        UnaryOperator<RewardOptions> of(String answer);
    }

    /**
     * The reward a function-mode click was aimed at: what it was, and where it was at the time.
     */
    private record Target(int index, KitItem reward) {}
}
