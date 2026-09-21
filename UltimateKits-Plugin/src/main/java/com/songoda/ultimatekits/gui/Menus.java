package com.songoda.ultimatekits.gui;

import com.songoda.core.vortexcore.text.MiniMessagePlaceholder;
import com.songoda.core.vortexcore.text.lang.Lang;
import com.songoda.ultimatekits.api.block.BlockPosition;
import com.songoda.ultimatekits.api.block.DecorFlags;
import com.songoda.ultimatekits.api.block.KitBlock;
import com.songoda.ultimatekits.api.cooldown.CooldownManager;
import com.songoda.ultimatekits.api.give.GiveRequest;
import com.songoda.ultimatekits.api.give.GiveResult;
import com.songoda.ultimatekits.api.give.GiveSource;
import com.songoda.ultimatekits.api.give.KitGiver;
import com.songoda.ultimatekits.api.kit.Kit;
import com.songoda.ultimatekits.api.kit.KitCategory;
import com.songoda.ultimatekits.Permissions;
import com.songoda.ultimatekits.block.KitBlockManagerImpl;
import com.songoda.ultimatekits.kit.KitManagerImpl;
import com.songoda.ultimatekits.config.Settings;
import com.songoda.ultimatekits.economy.Economy;
import com.songoda.ultimatekits.gui.admin.BlockEditorGui;
import com.songoda.ultimatekits.gui.admin.CategoryEditor;
import com.songoda.ultimatekits.gui.admin.DecorOptionsGui;
import com.songoda.ultimatekits.gui.admin.KitEditor;
import com.songoda.ultimatekits.gui.player.CategorySelectorGui;
import com.songoda.ultimatekits.gui.player.ConfirmBuyGui;
import com.songoda.ultimatekits.gui.player.KitSelectorGui;
import com.songoda.ultimatekits.gui.player.KitSelectorModel;
import com.songoda.ultimatekits.gui.player.PreviewGui;
import com.songoda.ultimatekits.gui.player.PreviewModel;
import com.songoda.ultimatekits.reward.GiveMessages;
import net.vortexdevelopment.vinject.annotation.component.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;

/**
 * Opens the player menus, and the only way another package does so. Everything a menu shows is
 * read from the services at the moment it opens, so a reopened menu never shows what the plugin
 * knew last time (design 6.5).
 */
@Component
public final class Menus {

    private final KitManagerImpl kits;
    private final KitBlockManagerImpl blocks;
    private final KitGiver giver;
    private final GiveMessages giveMessages;
    private final Economy economy;
    private final MenuContext context;
    private final Texts texts;
    private final KitSelectorModel selectorModel;
    private final PreviewModel previewModel;
    private final KitSelectorGui selectorGui;
    private final CategorySelectorGui categoryGui;
    private final PreviewGui previewGui;
    private final ConfirmBuyGui confirmGui;
    private final BlockEditorGui blockEditorGui;
    private final DecorOptionsGui decorOptionsGui;
    private final KitEditor editor;
    private final CategoryEditor categoryEditor;

    public Menus(MenuContext context, KitManagerImpl kits, KitBlockManagerImpl blocks, KitGiver giver,
                 GiveMessages giveMessages, CooldownManager cooldowns, Economy economy, Settings settings,
                 KitEditor editor, CategoryEditor categoryEditor) {
        this.kits = kits;
        this.editor = editor;
        this.categoryEditor = categoryEditor;
        this.blocks = blocks;
        this.giver = giver;
        this.giveMessages = giveMessages;
        this.economy = economy;
        this.context = context;
        this.texts = context.texts();
        this.selectorModel = new KitSelectorModel(kits, cooldowns, economy, texts, context.itemText());
        this.previewModel = new PreviewModel(settings, economy, texts, context.itemText());
        this.selectorGui = new KitSelectorGui(context);
        this.categoryGui = new CategorySelectorGui(context);
        this.previewGui = new PreviewGui(context);
        this.confirmGui = new ConfirmBuyGui(context);
        this.blockEditorGui = new BlockEditorGui(context);
        this.decorOptionsGui = new DecorOptionsGui(context);
    }

    /**
     * The block and its kit are read again on every open, so cycling the type or flipping a
     * decoration shows the new state rather than the one the menu was built with.
     */
    public void openBlockEditor(Player player, BlockPosition position) {
        onBlock(player, position, (block, kit) -> blockEditorGui.open(player, block, kit,
                viewer -> cycleType(viewer, position),
                viewer -> openDecorOptions(viewer, position),
                viewer -> openKitEditor(viewer, kit, reviewer -> openBlockEditor(reviewer, position))));
    }

    public void openDecorOptions(Player player, BlockPosition position) {
        onBlock(player, position, (block, kit) -> decorOptionsGui.open(player, block, kit,
                viewer -> openBlockEditor(viewer, position),
                viewer -> toggleDecor(viewer, position, flags -> new DecorFlags(!flags.hologram(),
                        flags.particles(), flags.displayItems(), flags.displayItemOverride())),
                viewer -> toggleDecor(viewer, position, flags -> new DecorFlags(flags.hologram(),
                        !flags.particles(), flags.displayItems(), flags.displayItemOverride())),
                viewer -> toggleDecor(viewer, position, flags -> new DecorFlags(flags.hologram(),
                        flags.particles(), !flags.displayItems(), flags.displayItemOverride())),
                viewer -> toggleDecor(viewer, position, flags -> new DecorFlags(flags.hologram(),
                        flags.particles(), flags.displayItems(), !flags.displayItemOverride()))));
    }

    private void cycleType(Player player, BlockPosition position) {
        blocks.getBlock(position).ifPresent(block -> blocks.setType(position, block.type().next()));
        openBlockEditor(player, position);
    }

    private void toggleDecor(Player player, BlockPosition position, UnaryOperator<DecorFlags> change) {
        blocks.getBlock(position).ifPresent(block -> blocks.setDecor(position, change.apply(block.decor())));
        openDecorOptions(player, position);
    }

    private void onBlock(Player player, BlockPosition position, BiConsumer<KitBlock, Kit> open) {
        Optional<KitBlock> block = blocks.getBlock(position);
        Optional<Kit> kit = block.flatMap(bound -> kits.getKit(bound.kitKey()));
        if (block.isEmpty() || kit.isEmpty()) {
            player.closeInventory();
            Lang.send(player, "Commands.Not A Kit Block");
            return;
        }
        open.accept(block.get(), kit.get());
    }

    public void openKits(Player player) {
        openKits(player, false);
    }

    private void openKits(Player player, boolean reordering) {
        List<MenuButton> categories = categoryButtons(player);
        if (categories.isEmpty()) {
            openSelector(player, selectorModel.entries(player, null), null, this::openKits, reordering);
            return;
        }
        categoryGui.open(player, categories);
    }

    public void openCategory(Player player, KitCategory category) {
        openCategory(player, category, false);
    }

    private void openCategory(Player player, KitCategory category, boolean reordering) {
        openSelector(player, selectorModel.entries(player, category.key()), this::openKits,
                (viewer, mode) -> openCategory(viewer, category, mode), reordering);
    }

    public void openUncategorised(Player player) {
        openUncategorised(player, false);
    }

    private void openUncategorised(Player player, boolean reordering) {
        openSelector(player, selectorModel.uncategorisedEntries(player), this::openKits,
                this::openUncategorised, reordering);
    }

    /**
     * {@code up} is where the selector's own back button goes; {@code reopen} is how the menus it
     * opens come back to it, rebuilt from the services rather than re-shown (design 6.5), with the
     * reorder mode it should come back in.
     */
    private void openSelector(Player player, List<KitSelectorModel.Entry> entries,
                              @Nullable Consumer<Player> up, BiConsumer<Player, Boolean> reopen,
                              boolean reordering) {
        Consumer<Player> back = viewer -> reopen.accept(viewer, false);
        selectorGui.open(player, entries, up,
                (viewer, kit) -> openPreview(viewer, kit, back),
                (viewer, kit) -> claimOrBuy(viewer, kit, back),
                editMode(player, reopen, reordering));
    }

    private KitSelectorGui.@Nullable EditMode editMode(Player player, BiConsumer<Player, Boolean> reopen,
                                                       boolean reordering) {
        if (!player.hasPermission(Permissions.ADMIN)) {
            return null;
        }
        return new KitSelectorGui.EditMode(reordering,
                viewer -> reopen.accept(viewer, !reordering),
                (viewer, kit) -> move(viewer, kit, reopen, true),
                (viewer, kit) -> move(viewer, kit, reopen, false));
    }

    private void move(Player player, Kit kit, BiConsumer<Player, Boolean> reopen, boolean left) {
        if (left) {
            kits.moveLeft(kit.key());
        } else {
            kits.moveRight(kit.key());
        }
        reopen.accept(player, true);
    }

    public void openKitEditor(Player player, Kit kit) {
        openKitEditor(player, kit, null);
    }

    public void openKitEditor(Player player, Kit kit, @Nullable Consumer<Player> back) {
        editor.open(player, kit, back);
    }

    public void openCategoryEditor(Player player) {
        categoryEditor.open(player);
    }

    public void openPreview(Player player, Kit kit) {
        openPreview(player, kit, null);
    }

    /**
     * The only gate on previewing: the preview permission, refused here however the preview was
     * reached - command, block, crate or menu. A hidden kit previews normally; an admin who binds
     * one to a block, or a crate that names one, is deliberately handing out that access.
     */
    public void openPreview(Player player, Kit kit, @Nullable Consumer<Player> back) {
        if (!mayPreview(player, kit)) {
            Lang.send(player, "Commands.No Permission");
            return;
        }
        Lang.send(player, "General.Previewing Kit", new MiniMessagePlaceholder("kit", kit.displayName()));
        previewGui.open(player, kit, previewModel.previewItems(kit, player), back,
                buyOption(player, kit, back), editOption(player, kit, back));
    }

    boolean mayPreview(Player player, Kit kit) {
        return player.hasPermission(Permissions.ADMIN) || kits.mayPreview(player, kit);
    }

    public void openBuy(Player player, Kit kit) {
        buy(player, kit, null);
    }

    public void openConfirmBuy(Player player, Kit kit, @Nullable Consumer<Player> back) {
        confirmGui.open(player, kit, priceText(kit),
                viewer -> purchase(viewer, kit), viewer -> cancelPurchase(viewer, back));
    }

    private @Nullable Consumer<Player> editOption(Player player, Kit kit, @Nullable Consumer<Player> back) {
        if (!player.hasPermission(Permissions.ADMIN)) {
            return null;
        }
        return viewer -> editor.open(viewer, kit, reviewer -> openPreview(reviewer, kit, back));
    }

    private @Nullable PreviewGui.BuyOption buyOption(Player player, Kit kit, @Nullable Consumer<Player> back) {
        if (!kit.isBuyable()) {
            return null;
        }
        return new PreviewGui.BuyOption(priceText(kit), player.hasPermission(Permissions.claim(kit)),
                viewer -> claimOrBuy(viewer, kit, back));
    }

    public void claimOrBuy(Player player, Kit kit) {
        claimOrBuy(player, kit, null);
    }

    /**
     * Only the routing lives here: which of the two requests the pipeline is given. Every rule
     * the request is judged by - permission, cooldown, price, inventory space - stays in it.
     * Design 7.5: a kit the player cannot claim but may buy goes through the buy flow, so the
     * cooldown is untouched until something is actually delivered.
     */
    private void claimOrBuy(Player player, Kit kit, @Nullable Consumer<Player> back) {
        if (kit.isBuyable() && !player.hasPermission(Permissions.claim(kit))) {
            buy(player, kit, back);
            return;
        }
        player.closeInventory();
        GiveResult result = giver.give(GiveRequest.claim(player, kit));
        giveMessages.send(player, kit, GiveSource.CLAIM, result);
    }

    private void buy(Player player, Kit kit, @Nullable Consumer<Player> back) {
        if (!player.hasPermission(Permissions.buy(kit))) {
            player.closeInventory();
            Lang.send(player, "General.No Permission", new MiniMessagePlaceholder("kit", kit.displayName()));
            return;
        }
        if (kit.link().isPresent()) {
            player.closeInventory();
            Lang.send(player, "General.Buy Link", new MiniMessagePlaceholder("kit", kit.displayName()),
                    new MiniMessagePlaceholder("value", kit.link().get()));
            return;
        }
        openConfirmBuy(player, kit, back);
    }

    private void purchase(Player player, Kit kit) {
        player.closeInventory();
        GiveResult result = giver.give(GiveRequest.purchase(player, kit));
        giveMessages.send(player, kit, GiveSource.PURCHASE, result);
    }

    private void cancelPurchase(Player player, @Nullable Consumer<Player> back) {
        Lang.send(player, "General.Purchase Cancelled");
        if (back == null) {
            player.closeInventory();
            return;
        }
        back.accept(player);
    }

    private List<MenuButton> categoryButtons(Player player) {
        List<MenuButton> buttons = new ArrayList<>();
        for (KitCategory category : kits.getCategories()) {
            if (!selectorModel.entries(player, category.key()).isEmpty()) {
                buttons.add(new MenuButton(categoryIcon(category), viewer -> openCategory(viewer, category)));
            }
        }
        if (!buttons.isEmpty() && !selectorModel.uncategorisedEntries(player).isEmpty()) {
            buttons.add(new MenuButton(otherKitsIcon(), this::openUncategorised));
        }
        return buttons;
    }

    private ItemStack categoryIcon(KitCategory category) {
        return context.style().labelled(category.icon().clone(), category.displayName(),
                List.of(texts.text("Gui.Categories.Category Lore")));
    }

    private ItemStack otherKitsIcon() {
        return context.style().labelled(new ItemStack(Material.CHEST),
                texts.text("Gui.Categories.Other Kits Name"),
                List.of(texts.text("Gui.Categories.Other Kits Lore")));
    }

    private String priceText(Kit kit) {
        return economy.format(kit.salePrice().orElse(BigDecimal.ZERO));
    }
}
