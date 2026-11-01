package com.songoda.ultimatekits.api;

import com.songoda.core.vinject.annotation.Api;
import com.songoda.ultimatekits.api.block.KitBlockManager;
import com.songoda.ultimatekits.api.cooldown.CooldownManager;
import com.songoda.ultimatekits.api.give.KitGiver;
import com.songoda.ultimatekits.api.kit.KitManager;
import lombok.Getter;
import net.vortexdevelopment.vinject.annotation.Inject;
import org.jetbrains.annotations.NotNull;

/**
 * Public entry point for UltimateKits services.
 */
@Api
public final class UltimateKitsApi {

    /**
     * The manager for configured kits and categories.
     */
    @Inject @Getter(onMethod_ = @NotNull) private static KitManager kitManager;

    /**
     * The manager for world blocks bound to kits.
     */
    @Inject @Getter(onMethod_ = @NotNull) private static KitBlockManager kitBlockManager;

    /**
     * The manager for per-player kit cooldowns and claims.
     */
    @Inject @Getter(onMethod_ = @NotNull) private static CooldownManager cooldownManager;

    /**
     * The service that performs kit gives.
     */
    @Inject @Getter(onMethod_ = @NotNull) private static KitGiver kitGiver;

    private UltimateKitsApi() {
    }
}
