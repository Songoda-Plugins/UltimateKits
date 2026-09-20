package com.songoda.ultimatekits.api.kit;

import org.bukkit.inventory.ItemStack;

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
    String key();

    /**
     * Returns the kit's display name: its {@link #title()} if set, otherwise a name derived from
     * its {@link #key()}.
     *
     * @return the kit's display name
     */
    String displayName();

    /**
     * Returns the kit's configured title, if one has been set.
     *
     * @return the kit's title
     */
    Optional<String> title();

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
    Optional<BigDecimal> price();

    /**
     * Returns the URL of an external store link for this kit, if one is configured.
     *
     * @return the kit's purchase link
     */
    Optional<String> link();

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
    Optional<ItemStack> displayItem();

    /**
     * Returns the key of the category this kit belongs to, if any.
     *
     * @return the kit's category key
     */
    Optional<String> categoryKey();

    /**
     * Returns the animation played when this kit is given.
     *
     * @return the kit's animation
     */
    KitAnimation animation();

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
    List<KitItem> items();

    /**
     * Returns whether this kit can only ever be claimed once.
     *
     * @return true if the kit is single use
     */
    default boolean isSingleUse() {
        return delaySeconds() < 0;
    }

    /**
     * Returns whether this kit can be bought, either through the server's economy or an
     * external link.
     *
     * @return true if the kit is buyable
     */
    default boolean isBuyable() {
        return price().isPresent() || link().isPresent();
    }
}
