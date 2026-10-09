package com.songoda.ultimatekits.api;

import org.jetbrains.annotations.NotNull;

/**
 * Holds the {@link UltimateKitsApi} instance registered by the UltimateKits plugin, so other
 * plugins can look it up without a hard compile-time dependency on the plugin itself. The plugin
 * registers and unregisters on the main thread during enable/disable, but readers may call
 * {@link #get()} and {@link #isAvailable()} from any thread.
 */
public final class UltimateKitsProvider {

    private static volatile UltimateKitsApi instance;

    private UltimateKitsProvider() {
    }

    /**
     * Returns the currently registered API instance.
     *
     * @return the registered API instance
     * @throws IllegalStateException if no instance is registered
     */
    public static @NotNull UltimateKitsApi get() {
        if (instance == null) {
            throw new IllegalStateException("UltimateKitsApi is not registered");
        }
        return instance;
    }

    /**
     * Returns whether an API instance is currently registered.
     *
     * @return true if an instance is registered
     */
    public static boolean isAvailable() {
        return instance != null;
    }

    /**
     * Registers the API instance. Intended for use by the UltimateKits plugin only.
     *
     * @param api the API instance to register
     */
    public static void register(@NotNull UltimateKitsApi api) {
        instance = api;
    }

    /**
     * Clears the registered API instance.
     */
    public static void unregister() {
        instance = null;
    }
}
