package com.songoda.ultimatekits.gui.admin;

import com.songoda.core.vortexcore.text.MiniMessagePlaceholder;
import com.songoda.core.vortexcore.text.lang.Lang;
import com.songoda.ultimatekits.api.kit.KitCategory;
import com.songoda.ultimatekits.category.CategoryManager;
import com.songoda.ultimatekits.economy.Economy;
import com.songoda.ultimatekits.gui.MenuContext;
import com.songoda.ultimatekits.kit.KitDefinition;
import com.songoda.ultimatekits.kit.KitManagerImpl;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.function.Consumer;

/**
 * The three option menus a kit is configured through (feature spec 5.7 to 5.9). Every action has
 * the same shape: ask the admin, change the kit, say what happened, and draw the menu again from
 * what the kit now says.
 */
final class KitOptionsMenus {

    /**
     * How an option menu gets back to the editor it was opened from.
     */
    interface ReopenEditor {

        void open(Player admin, String kitKey, @Nullable Consumer<Player> back);
    }

    private final MenuContext context;
    private final KitManagerImpl kits;
    private final CategoryManager categories;
    private final Economy economy;
    private final EditorPrompts dialogs;
    private final ReopenEditor editor;
    private final GeneralOptionsGui generalGui;
    private final SellingOptionsGui sellingGui;
    private final GuiOptionsGui guiOptionsGui;

    KitOptionsMenus(MenuContext context, KitManagerImpl kits, CategoryManager categories, Economy economy,
                    EditorPrompts dialogs, ReopenEditor editor) {
        this.context = context;
        this.kits = kits;
        this.categories = categories;
        this.economy = economy;
        this.dialogs = dialogs;
        this.editor = editor;
        this.generalGui = new GeneralOptionsGui(context);
        this.sellingGui = new SellingOptionsGui(context);
        this.guiOptionsGui = new GuiOptionsGui(context);
    }

    // -- general ----------------------------------------------------------------------------

    void openGeneral(Player admin, String kitKey, @Nullable Consumer<Player> back) {
        dialogs.closeQuietly(admin);
        KitDefinition kit = dialogs.definition(admin, kitKey);
        if (kit == null) {
            return;
        }
        generalGui.open(admin, kit, delayText(kit), categoryText(kit),
                viewer -> editor.open(viewer, kitKey, back),
                viewer -> promptDelay(viewer, kitKey, back),
                viewer -> promptCategory(viewer, kitKey, back),
                viewer -> clearCategory(viewer, kitKey, back),
                viewer -> promptDestroy(viewer, kitKey, back));
    }

    private void promptDelay(Player admin, String kitKey, @Nullable Consumer<Player> back) {
        dialogs.askNumber(admin, "Prompts.Kit Delay", (player, seconds) -> {
            kits.update(kitKey, kit -> kit.setDelaySeconds(seconds.longValue()));
            openGeneral(player, kitKey, back);
        }, player -> openGeneral(player, kitKey, back));
    }

    private void promptCategory(Player admin, String kitKey, @Nullable Consumer<Player> back) {
        dialogs.ask(admin, "Prompts.Kit Category", (player, answer) -> {
            Optional<KitCategory> category = categories.findByDisplayName(answer);
            if (category.isEmpty()) {
                Lang.send(player, "Commands.Unknown Category");
            } else {
                kits.update(kitKey, kit -> kit.setCategoryKey(category.get().key()));
                Lang.send(player, "Commands.Category Assigned",
                        new MiniMessagePlaceholder("kit", kits.displayNameOf(kitKey)),
                        new MiniMessagePlaceholder("value", category.get().displayName()));
            }
            openGeneral(player, kitKey, back);
        }, player -> openGeneral(player, kitKey, back));
    }

    private void clearCategory(Player admin, String kitKey, @Nullable Consumer<Player> back) {
        kits.update(kitKey, KitDefinition::clearCategory);
        Lang.send(admin, "Commands.Category Cleared",
                new MiniMessagePlaceholder("kit", kits.displayNameOf(kitKey)));
        openGeneral(admin, kitKey, back);
    }

    private void promptDestroy(Player admin, String kitKey, @Nullable Consumer<Player> back) {
        dialogs.ask(admin, "Prompts.Kit Destroy", new MiniMessagePlaceholder("kit", kitKey), (player, answer) -> {
            if (!answer.equals(kitKey)) {
                Lang.send(player, "Commands.Kit Not Destroyed");
                openGeneral(player, kitKey, back);
                return;
            }
            kits.deleteKit(kitKey);
            Lang.send(player, "Commands.Kit Destroyed");
        }, player -> openGeneral(player, kitKey, back));
    }

    // -- selling ----------------------------------------------------------------------------

    void openSelling(Player admin, String kitKey, @Nullable Consumer<Player> back) {
        dialogs.closeQuietly(admin);
        KitDefinition kit = dialogs.definition(admin, kitKey);
        if (kit == null) {
            return;
        }
        sellingGui.open(admin, kit, kit.link().orElseGet(this::unset),
                kit.price().map(economy::format).orElseGet(this::unset),
                viewer -> editor.open(viewer, kitKey, back),
                viewer -> clearSale(viewer, kitKey, back),
                viewer -> promptLink(viewer, kitKey, back),
                viewer -> promptPrice(viewer, kitKey, back));
    }

    private void clearSale(Player admin, String kitKey, @Nullable Consumer<Player> back) {
        kits.update(kitKey, KitDefinition::clearSale);
        openSelling(admin, kitKey, back);
    }

    private void promptLink(Player admin, String kitKey, @Nullable Consumer<Player> back) {
        dialogs.ask(admin, "Prompts.Kit Link", (player, answer) -> {
            boolean hadPrice = kits.getDefinition(kitKey).flatMap(KitDefinition::price).isPresent();
            kits.update(kitKey, kit -> kit.setLink(answer));
            if (hadPrice) {
                Lang.send(player, "Commands.Link Replaces Price");
            }
            openSelling(player, kitKey, back);
        }, player -> openSelling(player, kitKey, back));
    }

    private void promptPrice(Player admin, String kitKey, @Nullable Consumer<Player> back) {
        if (!economy.isAvailable()) {
            Lang.send(admin, "Commands.No Economy Plugin");
            return;
        }
        dialogs.askNumber(admin, "Prompts.Kit Price", (player, amount) -> {
            if (amount.signum() <= 0) {
                Lang.send(player, "Commands.Not A Positive Number",
                        new MiniMessagePlaceholder("value", amount.toPlainString()));
                openSelling(player, kitKey, back);
                return;
            }
            boolean hadLink = kits.getDefinition(kitKey).flatMap(KitDefinition::link).isPresent();
            kits.update(kitKey, kit -> kit.setPrice(amount));
            if (hadLink) {
                Lang.send(player, "Commands.Price Replaces Link");
            }
            openSelling(player, kitKey, back);
        }, player -> openSelling(player, kitKey, back));
    }

    // -- appearance -------------------------------------------------------------------------

    void openAppearance(Player admin, String kitKey, @Nullable Consumer<Player> back) {
        dialogs.closeQuietly(admin);
        KitDefinition kit = dialogs.definition(admin, kitKey);
        if (kit == null) {
            return;
        }
        guiOptionsGui.open(admin, kit, kit.title().orElseGet(this::unset),
                viewer -> editor.open(viewer, kitKey, back),
                viewer -> promptTitle(viewer, kitKey, back),
                viewer -> resetTitle(viewer, kitKey, back),
                viewer -> setDisplayItem(viewer, kitKey, back),
                viewer -> removeDisplayItem(viewer, kitKey, back),
                viewer -> toggleHidden(viewer, kitKey, back));
    }

    private void promptTitle(Player admin, String kitKey, @Nullable Consumer<Player> back) {
        dialogs.ask(admin, "Prompts.Kit Title", (player, answer) -> {
            kits.update(kitKey, kit -> kit.setTitle(answer));
            Lang.send(player, "Commands.Title Set", new MiniMessagePlaceholder("value", answer),
                    new MiniMessagePlaceholder("kit", kits.displayNameOf(kitKey)));
            openAppearance(player, kitKey, back);
        }, player -> openAppearance(player, kitKey, back));
    }

    private void resetTitle(Player admin, String kitKey, @Nullable Consumer<Player> back) {
        kits.update(kitKey, KitDefinition::clearTitle);
        Lang.send(admin, "Commands.Title Reset", new MiniMessagePlaceholder("kit", kits.displayNameOf(kitKey)));
        openAppearance(admin, kitKey, back);
    }

    private void setDisplayItem(Player admin, String kitKey, @Nullable Consumer<Player> back) {
        ItemStack hand = admin.getInventory().getItemInMainHand();
        if (hand.getType().isAir()) {
            Lang.send(admin, "Commands.Must Hold Item");
            return;
        }
        kits.update(kitKey, kit -> kit.setDisplayItem(hand.clone()));
        Lang.send(admin, "Commands.Display Item Set",
                new MiniMessagePlaceholder("kit", kits.displayNameOf(kitKey)));
        openAppearance(admin, kitKey, back);
    }

    private void removeDisplayItem(Player admin, String kitKey, @Nullable Consumer<Player> back) {
        kits.update(kitKey, KitDefinition::clearDisplayItem);
        Lang.send(admin, "Commands.Display Item Reset",
                new MiniMessagePlaceholder("kit", kits.displayNameOf(kitKey)));
        openAppearance(admin, kitKey, back);
    }

    private void toggleHidden(Player admin, String kitKey, @Nullable Consumer<Player> back) {
        kits.update(kitKey, kit -> kit.setHidden(!kit.hidden()));
        openAppearance(admin, kitKey, back);
    }

    // -- shared -----------------------------------------------------------------------------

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
}
