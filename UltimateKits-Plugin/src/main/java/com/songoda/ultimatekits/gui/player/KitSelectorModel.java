package com.songoda.ultimatekits.gui.player;

import com.songoda.core.vortexcore.text.MiniMessagePlaceholder;
import com.songoda.ultimatekits.api.cooldown.CooldownManager;
import com.songoda.ultimatekits.api.kit.Kit;
import com.songoda.ultimatekits.api.kit.KitCategory;
import com.songoda.ultimatekits.api.kit.KitManager;
import com.songoda.ultimatekits.Permissions;
import com.songoda.ultimatekits.economy.Economy;
import com.songoda.ultimatekits.gui.ItemText;
import com.songoda.ultimatekits.gui.Texts;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The buttons behind the kit selector: which kits a viewer sees and what their lore says.
 */
public final class KitSelectorModel {

    public record Entry(Kit kit, ItemStack icon, List<String> lore) {}

    private final KitManager kits;
    private final CooldownManager cooldowns;
    private final Economy economy;
    private final Texts texts;
    private final ItemText itemText;

    public KitSelectorModel(KitManager kits, CooldownManager cooldowns, Economy economy,
                            Texts texts, ItemText itemText) {
        this.kits = kits;
        this.cooldowns = cooldowns;
        this.economy = economy;
        this.texts = texts;
        this.itemText = itemText;
    }

    public List<Entry> entries(Player viewer, @Nullable String categoryKey) {
        return toEntries(viewer, kitsIn(viewer, categoryKey));
    }

    public List<Kit> kitsIn(Player viewer, @Nullable String categoryKey) {
        return kits.getVisibleKits(viewer).stream()
                .filter(kit -> categoryKey == null || kit.categoryKey().filter(categoryKey::equals).isPresent())
                .toList();
    }

    /**
     * A kit whose category was deleted counts as uncategorised, so it stays reachable through the
     * "other kits" button instead of disappearing from every menu.
     */
    public List<Kit> uncategorisedKits(Player viewer) {
        Set<String> known = kits.getCategories().stream().map(KitCategory::key).collect(Collectors.toSet());
        return kits.getVisibleKits(viewer).stream()
                .filter(kit -> kit.categoryKey().filter(known::contains).isEmpty())
                .toList();
    }

    public List<Entry> uncategorisedEntries(Player viewer) {
        return toEntries(viewer, uncategorisedKits(viewer));
    }

    private List<Entry> toEntries(Player viewer, List<Kit> visible) {
        return visible.stream().map(kit -> entry(viewer, kit)).toList();
    }

    private Entry entry(Player viewer, Kit kit) {
        ItemStack icon = kit.displayItem().map(ItemStack::clone).orElseGet(() -> new ItemStack(Material.ENCHANTED_BOOK));
        List<String> lore = lore(viewer, kit);
        itemText.name(icon, kit.displayName());
        itemText.lore(icon, lore);
        return new Entry(kit, icon, lore);
    }

    private List<String> lore(Player viewer, Kit kit) {
        List<String> lore = new ArrayList<>();
        saleLine(viewer, kit).ifPresent(lore::add);
        if (hasNoAccess(viewer, kit)) {
            lore.add(texts.text("Gui.Selector.Rank Up Hint"));
        }
        lore.add(texts.text("Gui.Selector.Cooldown", new MiniMessagePlaceholder("value", cooldownText(viewer, kit))));
        lore.addAll(texts.lines("Gui.Selector.Click Hints"));
        return List.copyOf(lore);
    }

    private Optional<String> saleLine(Player viewer, Kit kit) {
        if (!kit.isBuyable()) {
            return Optional.empty();
        }
        if (mayClaim(viewer, kit)) {
            return Optional.of(texts.text("Gui.Selector.Kit Free"));
        }
        if (kit.link().isPresent()) {
            return Optional.of(texts.text("Gui.Selector.Kit Link"));
        }
        return kit.salePrice().map(price -> texts.text("Gui.Selector.Kit Price",
                new MiniMessagePlaceholder("price", economy.format(price))));
    }

    private String cooldownText(Player viewer, Kit kit) {
        if (hasNoAccess(viewer, kit)) {
            return texts.text("General.Cooldown No Access");
        }
        if (kit.isSingleUse() && cooldowns.hasClaimed(viewer.getUniqueId(), kit)) {
            return texts.text("General.Cooldown Claimed");
        }
        return cooldowns.getRemaining(viewer.getUniqueId(), kit)
                .filter(remaining -> remaining.compareTo(Duration.ZERO) > 0)
                .map(remaining -> texts.time(remaining.toSeconds()))
                .orElseGet(() -> texts.text("General.Cooldown Ready"));
    }

    private static boolean hasNoAccess(Player viewer, Kit kit) {
        return !mayClaim(viewer, kit) && !mayBuy(viewer, kit);
    }

    private static boolean mayClaim(Player viewer, Kit kit) {
        return viewer.hasPermission(Permissions.claim(kit));
    }

    private static boolean mayBuy(Player viewer, Kit kit) {
        return kit.isBuyable() && viewer.hasPermission(Permissions.buy(kit));
    }
}
