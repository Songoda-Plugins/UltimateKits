package com.songoda.ultimatekits.api.event;

import com.songoda.ultimatekits.api.give.GiveSource;
import com.songoda.ultimatekits.api.kit.Kit;
import com.songoda.ultimatekits.api.kit.KitItem;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Called on the main thread after a kit has been given to a player.
 */
public class KitGivenEvent extends PlayerEvent {

    private static final HandlerList HANDLERS = new HandlerList();

    private final Kit kit;
    private final GiveSource source;
    private final List<KitItem> rewards;

    /**
     * Creates the event for a completed give.
     *
     * @param who the player who received the kit
     * @param kit the kit that was given
     * @param source what triggered the give
     * @param rewards the rewards that were granted
     */
    public KitGivenEvent(@NotNull Player who, @NotNull Kit kit, @NotNull GiveSource source,
                         @NotNull List<KitItem> rewards) {
        super(who);
        this.kit = kit;
        this.source = source;
        this.rewards = rewards;
    }

    /**
     * Returns the kit that was given.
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

    /**
     * Returns the rewards that were granted.
     *
     * @return the granted rewards
     */
    public @NotNull List<KitItem> getRewards() {
        return rewards;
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
