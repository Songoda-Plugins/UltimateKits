package com.songoda.ultimatekits.api.give;

import com.songoda.ultimatekits.api.kit.KitItem;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * The outcome of a {@link GiveRequest}.
 */
public sealed interface GiveResult permits GiveResult.Given, GiveResult.Refused {

    /**
     * The kit was given, with the rewards that were actually granted.
     *
     * @param rewards the rewards that were granted
     */
    record Given(@NotNull List<KitItem> rewards) implements GiveResult {}

    /**
     * The kit was not given.
     *
     * @param reason why the kit was not given
     */
    record Refused(@NotNull Reason reason) implements GiveResult {}

    /**
     * Why a give request was refused.
     */
    enum Reason {

        /**
         * The player lacks the permission required to receive the kit.
         */
        NO_PERMISSION,

        /**
         * The player must wait before claiming the kit again.
         */
        COOLDOWN,

        /**
         * The kit is single use and has already been claimed by the player.
         */
        ALREADY_CLAIMED,

        /**
         * The player's inventory does not have enough space for the rewards.
         */
        NO_SPACE,

        /**
         * No economy is available to charge the player.
         */
        NO_ECONOMY,

        /**
         * The player does not have enough funds to buy the kit.
         */
        INSUFFICIENT_FUNDS,

        /**
         * The give was cancelled by another plugin.
         */
        CANCELLED,

        /**
         * The kit is not configured to be purchased.
         */
        NOT_FOR_SALE,

        /**
         * The player's stored claims have not been read yet, so whether the kit may be claimed is
         * not known. The request is refused rather than risking a second claim.
         */
        NOT_READY,

        /**
         * The kit has no rewards to give.
         */
        NO_REWARDS
    }
}
