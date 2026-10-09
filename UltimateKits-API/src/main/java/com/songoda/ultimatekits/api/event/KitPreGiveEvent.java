package com.songoda.ultimatekits.api.event;

import com.songoda.ultimatekits.api.give.GiveSource;
import com.songoda.ultimatekits.api.kit.Kit;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;
import org.jetbrains.annotations.NotNull;

/**
 * Called on the main thread just before a kit is given to a player, so other plugins may cancel it.
 */
public class KitPreGiveEvent extends PlayerEvent implements Cancellable {

    private static final HandlerList HANDLERS = new HandlerList();

    private final Kit kit;
    private final GiveSource source;
    private boolean cancelled;

    /**
     * Creates the event for a pending give.
     *
     * @param who the player about to receive the kit
     * @param kit the kit about to be given
     * @param source what triggered the give
     */
    public KitPreGiveEvent(@NotNull Player who, @NotNull Kit kit, @NotNull GiveSource source) {
        super(who);
        this.kit = kit;
        this.source = source;
    }

    /**
     * Returns the kit about to be given.
     *
     * @return the kit
     */
    public @NotNull Kit getKit() {
        return kit;
    }

    /**
     * Returns what triggered the give.
     *
     * @return the give source
     */
    public @NotNull GiveSource getSource() {
        return source;
    }

    @Override
    public boolean isCancelled() {
        return cancelled;
    }

    @Override
    public void setCancelled(boolean cancel) {
        this.cancelled = cancel;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    /**
     * Returns the handler list Bukkit uses to dispatch this event.
     *
     * @return the handler list
     */
    public static @NotNull HandlerList getHandlerList() {
        return HANDLERS;
    }
}
