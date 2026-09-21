package com.songoda.ultimatekits.listener;

import com.songoda.core.vortexcore.compatibility.folia.SchedulerUtils;
import com.songoda.core.vortexcore.hooks.internal.ReloadHook;
import com.songoda.core.vortexcore.vinject.annotation.RegisterReloadHook;
import com.songoda.ultimatekits.api.give.GiveRequest;
import com.songoda.ultimatekits.api.give.GiveResult;
import com.songoda.ultimatekits.api.give.GiveSource;
import com.songoda.ultimatekits.api.give.KitGiver;
import com.songoda.ultimatekits.api.kit.Kit;
import com.songoda.ultimatekits.api.kit.KitManager;
import com.songoda.ultimatekits.config.GeneralSettingsView;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.Plugin;

import java.util.UUID;
import java.util.logging.Logger;

/**
 * Spec 3.9: a player's very first join gives them the configured starter kit one tick later, as
 * a forced give that also ignores inventory space, so a full inventory never costs a new player
 * their kit.
 *
 * <p>Priority 0 is below the configuration's default of 10, and the core runs the higher
 * priority first, so {@code GeneralSettings} has already been re-read from disk by the time
 * {@link #onReload()} checks it - matching {@code DecorLifecycle}, the only other reload hook in
 * this codebase, and its own reliance on that same ordering.
 */
@RegisterReloadHook(priority = 0)
public final class StarterKitListener implements Listener, ReloadHook {

    private static final long DELAY_TICKS = 1L;
    private static final Logger LOGGER = Logger.getLogger(StarterKitListener.class.getName());

    private final Plugin plugin;
    private final KitManager kits;
    private final KitGiver giver;
    private final GeneralSettingsView settings;

    public StarterKitListener(Plugin plugin, KitManager kits, KitGiver giver, GeneralSettingsView settings) {
        this.plugin = plugin;
        this.kits = kits;
        this.giver = giver;
        this.settings = settings;
        warnIfStarterKitMissing();
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        if (event.getPlayer().hasPlayedBefore()) {
            return;
        }
        UUID playerId = event.getPlayer().getUniqueId();
        SchedulerUtils.runTaskLater(plugin, () -> give(playerId), DELAY_TICKS);
    }

    @Override
    public void onReload() {
        warnIfStarterKitMissing();
    }

    /**
     * Resolved again rather than captured at join: a player who disconnects inside the one-tick
     * delay is simply not found here, instead of the delayed task holding a stale reference.
     */
    private void give(UUID playerId) {
        Player player = Bukkit.getPlayer(playerId);
        if (player == null) {
            return;
        }
        settings.starterKitKey().flatMap(kits::getKit).ifPresent(kit -> give(player, kit));
    }

    private void give(Player player, Kit kit) {
        GiveResult result = giver.give(GiveRequest.forced(player, kit, GiveSource.STARTER).withIgnoreInventorySpace());
        if (result instanceof GiveResult.Refused refused) {
            LOGGER.warning("Starter kit '" + kit.key() + "' was not given to " + player.getName()
                    + ": " + refused.reason());
        }
    }

    private void warnIfStarterKitMissing() {
        settings.starterKitKey()
                .filter(key -> kits.getKit(key).isEmpty())
                .ifPresent(key -> LOGGER.warning(
                        "Starter Kit '" + key + "' does not exist; no starter kit will be given."));
    }
}
