package com.songoda.ultimatekits.api.give;

import com.songoda.ultimatekits.api.kit.Kit;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.OptionalInt;

/**
 * A request to give a kit to a player, together with the rules that should apply to it.
 *
 * @param player the player to give the kit to
 * @param kit the kit to give
 * @param source what triggered the give
 * @param itemLimit the maximum number of reward items to give, or empty for all of them
 * @param multiplier how many times to repeat the kit's rewards
 * @param ignoreCooldown whether to skip the cooldown and single-use check
 * @param ignoreInventorySpace whether to skip the inventory space check
 * @param ignorePermission whether to skip the permission check
 */
public record GiveRequest(@NotNull Player player, @NotNull Kit kit, @NotNull GiveSource source,
                           @NotNull OptionalInt itemLimit, int multiplier, boolean ignoreCooldown,
                           boolean ignoreInventorySpace, boolean ignorePermission) {

    /**
     * Validates that the multiplier and, if present, the item limit are at least 1.
     */
    public GiveRequest {
        if (multiplier < 1) {
            throw new IllegalArgumentException("multiplier must be >= 1");
        }
        if (itemLimit.isPresent() && itemLimit.getAsInt() < 1) {
            throw new IllegalArgumentException("itemLimit must be >= 1");
        }
    }

    /**
     * Creates a plain claim request: all items, a single multiplier, nothing ignored.
     *
     * @param player the player claiming the kit
     * @param kit the kit being claimed
     * @return the claim request
     */
    public static @NotNull GiveRequest claim(@NotNull Player player, @NotNull Kit kit) {
        return new GiveRequest(player, kit, GiveSource.CLAIM, OptionalInt.empty(), 1, false, false, false);
    }

    /**
     * Creates a plain purchase request: all items, a single multiplier, nothing ignored.
     *
     * @param player the player buying the kit
     * @param kit the kit being bought
     * @return the purchase request
     */
    public static @NotNull GiveRequest purchase(@NotNull Player player, @NotNull Kit kit) {
        return new GiveRequest(player, kit, GiveSource.PURCHASE, OptionalInt.empty(), 1, false, false, false);
    }

    /**
     * Creates a request that ignores permission and cooldown checks, for administrative gives
     * such as admin commands or starter kits.
     *
     * @param player the player receiving the kit
     * @param kit the kit being given
     * @param source what triggered the give
     * @return the forced request
     */
    public static @NotNull GiveRequest forced(@NotNull Player player, @NotNull Kit kit,
                                               @NotNull GiveSource source) {
        return new GiveRequest(player, kit, source, OptionalInt.empty(), 1, true, false, true);
    }

    /**
     * Returns a copy of this request limited to the given number of reward items.
     *
     * @param limit the maximum number of reward items to give
     * @return the limited request
     */
    public @NotNull GiveRequest withItemLimit(int limit) {
        return new GiveRequest(player, kit, source, OptionalInt.of(limit), multiplier,
                ignoreCooldown, ignoreInventorySpace, ignorePermission);
    }

    /**
     * Returns a copy of this request with the given rewards multiplier.
     *
     * @param multiplier how many times to repeat the kit's rewards
     * @return the request with the new multiplier
     */
    public @NotNull GiveRequest withMultiplier(int multiplier) {
        return new GiveRequest(player, kit, source, itemLimit, multiplier,
                ignoreCooldown, ignoreInventorySpace, ignorePermission);
    }

    /**
     * Returns a copy of this request that skips the inventory space check.
     *
     * @return the request with inventory space ignored
     */
    public @NotNull GiveRequest withIgnoreInventorySpace() {
        return new GiveRequest(player, kit, source, itemLimit, multiplier,
                ignoreCooldown, true, ignorePermission);
    }
}
