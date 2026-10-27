package com.songoda.ultimatekits;

import com.songoda.core.compatibility.folia.SchedulerUtils;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.plugin.Plugin;

import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

/**
 * Runs world work on the thread that owns it. Without Folia the main thread owns everything, so
 * there an action called from the main thread runs at once, exactly as a direct call would. Once
 * the plugin is disabled nothing new is scheduled.
 */
public final class Regions {

    private Regions() {
    }

    public static void run(Plugin plugin, Location location, Runnable action) {
        if (SchedulerUtils.isOwnedByCurrentRegion(location)) {
            action.run();
        } else if (plugin.isEnabled()) {
            SchedulerUtils.runLocationTask(plugin, location, action);
        }
    }

    public static void run(Plugin plugin, Entity entity, Runnable action) {
        if (SchedulerUtils.isOwnedByCurrentRegion(entity)) {
            action.run();
        } else if (plugin.isEnabled()) {
            SchedulerUtils.runEntityTask(plugin, entity, action);
        }
    }

    /**
     * An entity that leaves before its turn, such as a player who quits, completes with
     * {@code ifRetired}.
     */
    public static <T> CompletableFuture<T> supply(Plugin plugin, Entity entity, Supplier<T> action, T ifRetired) {
        if (SchedulerUtils.isOwnedByCurrentRegion(entity)) {
            return CompletableFuture.completedFuture(action.get());
        }
        CompletableFuture<T> result = new CompletableFuture<>();
        SchedulerUtils.runEntityTask(plugin, entity, () -> result.complete(action.get()),
                () -> result.complete(ifRetired));
        return result;
    }
}
