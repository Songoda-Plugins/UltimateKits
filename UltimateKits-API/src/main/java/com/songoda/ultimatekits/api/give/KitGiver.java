package com.songoda.ultimatekits.api.give;

import org.jetbrains.annotations.NotNull;

/**
 * Performs kit gives, enforcing permission, cooldown, inventory space and economy rules.
 */
public interface KitGiver {

    /**
     * Attempts to give a kit as described by the given request.
     *
     * @param request the give request
     * @return the outcome of the give
     */
    @NotNull GiveResult give(@NotNull GiveRequest request);
}
