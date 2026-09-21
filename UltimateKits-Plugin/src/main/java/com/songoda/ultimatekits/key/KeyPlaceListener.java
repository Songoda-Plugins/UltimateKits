package com.songoda.ultimatekits.key;

import com.songoda.core.vortexcore.text.lang.Lang;
import com.songoda.core.vortexcore.vinject.annotation.RegisterListener;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockPlaceEvent;

/**
 * Spec 3.6: the default key is a tripwire hook, and a player who places one loses it. Keys stay
 * items.
 */
@RegisterListener
public final class KeyPlaceListener implements Listener {

    private final KeyItems keys;

    public KeyPlaceListener(KeyItems keys) {
        this.keys = keys;
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        if (keys.read(event.getItemInHand()).isEmpty()) {
            return;
        }
        event.setCancelled(true);
        Lang.send(event.getPlayer(), "General.Key Not Placeable");
    }
}
