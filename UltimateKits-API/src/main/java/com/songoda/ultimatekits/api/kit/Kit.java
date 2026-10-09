package com.songoda.ultimatekits.api.kit;

import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/**
 * A configured kit: its identity, purchase and cooldown rules, and the rewards it gives.
 */
public interface Kit {

    /**
     * Returns the kit's unique, machine-readable identifier.
     *
     * @return the kit key
     */
    @NotNull String key();

    /**
     * Returns the kit's display name: its {@link #title()} if set, otherwise a name derived from
     * its {@link #key()}.
     *
     * @return the kit's display name
     */
    @NotNull String displayName();

    /**
     * Returns the kit's configured title, if one has been set.
     *
     * @return the kit's title
     */
    @NotNull Optional<String> title();

    /**
     * Returns the cooldown, in seconds, between claims of this kit; 0 means no cooldown and a
     * negative value means the kit can only ever be claimed once.
     *
     * @return the kit's delay in seconds
     */
    long delaySeconds();

    /**
     * Returns the kit's purchase price, if it can be bought with the server's economy.
     *
     * @return the kit's price
     */
    @NotNull Optional<BigDecimal> price();

    /**
     * Returns the URL of an external store link for this kit, if one is configured.
     *
     * @return the kit's purchase link
     */
    @NotNull Optional<String> link();

    /**
     * Returns whether the kit is hidden from listings and previews.
     *
     * @return true if the kit is hidden
     */
    boolean hidden();

    /**
     * Returns the item shown to represent this kit in menus, if one is configured.
     *
     * @return the kit's display item
     */
    @NotNull Optional<ItemStack> displayItem();

    /**
     * Returns the key of the category this kit belongs to, if any.
     *
     * @return the kit's category key
     */
    @NotNull Optional<String> categoryKey();

    /**
     * Returns the animation played when this kit is given.
     *
     * @return the kit's animation
     */
    @NotNull KitAnimation animation();

    /**
     * Returns the kit's position in listings, relative to other kits.
     *
     * @return the kit's order
     */
    int order();

    /**
     * Returns the rewards this kit gives.
     *
     * @return the kit's items
     */
    @NotNull List<KitItem> items();

    /**
     * Returns whether this kit can only ever be claimed once.
     *
     * @return true if the kit is single use
     */
    default boolean isSingleUse() {
        return delaySeconds() < 0;
    }

    /**
     * Returns the amount this kit is really sold for. A configured price of zero or less is not a
     * sale: no economy accepts such a charge, so the kit is treated as not being for sale at all.
     *
     * @return the kit's sale price, or empty if the kit is not sold for money
     */
    default @NotNull Optional<BigDecimal> salePrice() {
        return price().filter(amount -> amount.signum() > 0);
    }

    /**
     * Returns whether this kit can be bought, either through the server's economy or an
     * external link.
     *
     * @return true if the kit is buyable
     */
    default boolean isBuyable() {
        return salePrice().isPresent() || link().isPresent();
    }
}
