package com.songoda.ultimatekits.listener;

import com.songoda.core.vinject.annotation.RegisterListener;
import com.songoda.ultimatekits.Regions;
import com.songoda.ultimatekits.cooldown.CooldownManagerImpl;
import com.songoda.ultimatekits.gui.admin.KitEditor;
import com.songoda.ultimatekits.reward.PendingRewardsImpl;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executor;
import java.util.logging.Level;
import java.util.logging.Logger;

@RegisterListener
public final class PlayerSessionListener implements Listener {

    private static final Logger LOGGER = Logger.getLogger(PlayerSessionListener.class.getName());

    private final Plugin plugin;
    private final CooldownManagerImpl cooldowns;
    private final PendingRewardsImpl pendingRewards;
    private final Executor mainThread;
    private final List<SessionCleanup> cleanups = new CopyOnWriteArrayList<>();

    public PlayerSessionListener(Plugin plugin, CooldownManagerImpl cooldowns, PendingRewardsImpl pendingRewards,
                                 Executor mainThread, KitEditor editor) {
        this.plugin = plugin;
        this.cooldowns = cooldowns;
        this.pendingRewards = pendingRewards;
        this.mainThread = mainThread;
        addCleanup(editor);
    }

    public void addCleanup(SessionCleanup cleanup) {
        cleanups.add(cleanup);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        UUID playerId = event.getPlayer().getUniqueId();
        cooldowns.load(playerId);
        pendingRewards.restore(playerId).thenRunAsync(() -> deliverPending(playerId), mainThread);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        pendingRewards.deliverAll(player);
        pendingRewards.unload(player.getUniqueId());
        cooldowns.unload(player.getUniqueId());
        runCleanups(player.getUniqueId());
    }

    /**
     * Looked up again instead of captured: the restore is asynchronous, and the player may have
     * left before it finished.
     */
    private void deliverPending(UUID playerId) {
        Player player = Bukkit.getPlayer(playerId);
        if (player != null) {
            Regions.run(plugin, player, () -> pendingRewards.deliverAll(player));
        }
    }

    private void runCleanups(UUID playerId) {
        for (SessionCleanup cleanup : cleanups) {
            try {
                cleanup.onSessionEnd(playerId);
            } catch (RuntimeException e) {
                LOGGER.log(Level.WARNING, e, () -> "A session cleanup threw for " + playerId);
            }
        }
    }
}
