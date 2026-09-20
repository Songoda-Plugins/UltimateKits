package com.songoda.ultimatekits.command;

import com.songoda.core.vortexcore.command.ParameterResolver;
import com.songoda.core.vortexcore.command.annotation.Resolver;
import com.songoda.ultimatekits.api.kit.Kit;
import com.songoda.ultimatekits.api.kit.KitManager;

import java.util.Set;

/**
 * Resolves a {@code Kit} command parameter from its key. The core hands an unresolvable parameter
 * to the command as {@code null} without a word to the sender, so every command method that takes
 * a kit answers the null itself.
 */
@Resolver
public final class KitResolver implements ParameterResolver<Kit> {

    private final KitManager kits;

    public KitResolver(KitManager kits) {
        this.kits = kits;
    }

    @Override
    public Kit resolve(String value) {
        return kits.getKit(value).orElse(null);
    }

    @Override
    public boolean supports(Class<?> type) {
        return type == Kit.class;
    }

    @Override
    public Set<Class<?>> getSupportedTypes() {
        return Set.of(Kit.class);
    }
}
