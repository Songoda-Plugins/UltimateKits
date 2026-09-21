package com.songoda.ultimatekits.gui.admin;

import com.songoda.core.vortexcore.text.MiniMessagePlaceholder;
import com.songoda.core.vortexcore.text.lang.Lang;
import com.songoda.ultimatekits.api.kit.KitCategory;
import com.songoda.ultimatekits.category.CategoryManager;
import com.songoda.ultimatekits.gui.MenuContext;
import com.songoda.ultimatekits.gui.Prompts;
import com.songoda.ultimatekits.kit.KitManagerImpl;
import net.vortexdevelopment.vinject.annotation.component.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * What the category editor's four buttons do (feature spec 5.12). Deleting goes through
 * {@code KitManagerImpl} rather than {@code CategoryManager}, because the kits that pointed at the
 * category have to be let go of as well - they stay, uncategorised.
 */
@Component
public final class CategoryEditor {

    private final CategoryManager categories;
    private final KitManagerImpl kits;
    private final Prompts prompts;
    private final CategoryEditorGui gui;

    public CategoryEditor(MenuContext context, CategoryManager categories, KitManagerImpl kits,
                          Prompts prompts) {
        this.categories = categories;
        this.kits = kits;
        this.prompts = prompts;
        this.gui = new CategoryEditorGui(context);
    }

    public void open(Player admin) {
        admin.closeInventory();
        gui.open(admin, categories.all(), new CategoryEditorGui.Actions(
                this::create, this::rename, this::setIcon, this::delete));
    }

    private void create(Player admin) {
        ask(admin, "Prompts.Category Name", (player, answer) -> {
            if (categories.isTaken(answer)) {
                Lang.send(player, "Commands.Category Exists");
            } else {
                add(player, answer);
            }
            open(player);
        });
    }

    private void add(Player admin, String name) {
        try {
            categories.create(name);
            Lang.send(admin, "Commands.Category Created", new MiniMessagePlaceholder("value", name));
        } catch (IllegalArgumentException e) {
            Lang.send(admin, "Commands.Invalid Kit Name", new MiniMessagePlaceholder("value", name));
        }
    }

    /**
     * Only the key is carried across the prompt, and it is looked up again: the category may have
     * been removed while the admin was typing.
     */
    private void rename(Player admin, KitCategory category) {
        String key = category.key();
        ask(admin, "Prompts.Category Rename", (player, answer) -> {
            if (categories.get(key).isEmpty()) {
                Lang.send(player, "Commands.Unknown Category");
            } else {
                categories.rename(key, answer);
                Lang.send(player, "Commands.Category Renamed", new MiniMessagePlaceholder("value", answer));
            }
            open(player);
        });
    }

    private void setIcon(Player admin, KitCategory category) {
        ItemStack hand = admin.getInventory().getItemInMainHand();
        if (hand.getType().isAir()) {
            Lang.send(admin, "Commands.Must Hold Item");
            return;
        }
        categories.setIcon(category.key(), hand.clone());
        Lang.send(admin, "Commands.Category Icon Set");
        open(admin);
    }

    private void delete(Player admin, KitCategory category) {
        kits.deleteCategory(category.key());
        Lang.send(admin, "Commands.Category Removed",
                new MiniMessagePlaceholder("value", category.displayName()));
        open(admin);
    }

    /**
     * A prompt outlives the tick it was asked in, so only the admin's id is kept and the player is
     * looked up again when the answer arrives (design 6.5).
     */
    private void ask(Player admin, String promptKey, BiConsumer<Player, String> onAnswer) {
        UUID adminId = admin.getUniqueId();
        admin.closeInventory();
        prompts.ask(admin, promptKey, answer -> later(adminId, player -> onAnswer.accept(player, answer)),
                () -> later(adminId, this::open));
    }

    private static void later(UUID adminId, Consumer<Player> action) {
        Player player = Bukkit.getPlayer(adminId);
        if (player == null) {
            return;
        }
        player.closeInventory();
        action.accept(player);
    }
}
