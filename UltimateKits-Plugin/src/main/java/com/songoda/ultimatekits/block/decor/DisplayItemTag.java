package com.songoda.ultimatekits.block.decor;

import com.songoda.ultimatekits.api.block.BlockPosition;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Entity;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.UUID;

/**
 * Marks the entities this plugin spawned: which run spawned them, and which kit block they belong
 * to. Design 6.4: the session id is new on every enable, so an entity left behind by a crash is
 * recognisable and can be removed before a new one takes its place. The block is written as well
 * so a floating item is still recognised as that block's own after it has drifted.
 */
public final class DisplayItemTag {

    private static final String SESSION_KEY = "display_item";
    private static final String BLOCK_KEY = "display_block";

    private final NamespacedKey sessionKey;
    private final NamespacedKey blockKey;
    private final String sessionId;

    public DisplayItemTag(Plugin plugin) {
        this(plugin, UUID.randomUUID().toString());
    }

    public DisplayItemTag(Plugin plugin, String sessionId) {
        this.sessionKey = new NamespacedKey(plugin, SESSION_KEY);
        this.blockKey = new NamespacedKey(plugin, BLOCK_KEY);
        this.sessionId = sessionId;
    }

    public void tag(Entity entity, BlockPosition position) {
        entity.getPersistentDataContainer().set(sessionKey, PersistentDataType.STRING, sessionId);
        entity.getPersistentDataContainer().set(blockKey, PersistentDataType.STRING, idOf(position));
    }

    public boolean isDisplayItem(Entity entity) {
        return entity.getPersistentDataContainer().has(sessionKey, PersistentDataType.STRING);
    }

    public boolean isFromAnEarlierSession(Entity entity) {
        return isDisplayItem(entity)
                && !sessionId.equals(entity.getPersistentDataContainer().get(sessionKey, PersistentDataType.STRING));
    }

    public boolean belongsTo(Entity entity, BlockPosition position) {
        return idOf(position).equals(entity.getPersistentDataContainer().get(blockKey, PersistentDataType.STRING));
    }

    private static String idOf(BlockPosition position) {
        return position.worldName() + ":" + position.x() + ":" + position.y() + ":" + position.z();
    }
}
