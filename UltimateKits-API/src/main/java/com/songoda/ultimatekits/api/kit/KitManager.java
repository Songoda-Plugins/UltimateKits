package com.songoda.ultimatekits.api.kit;

import org.bukkit.entity.Player;

import java.util.List;
import java.util.Optional;

/**
 * Owns the server's configured kits and categories.
 */
public interface KitManager {

    /**
     * Returns the kit with the given key, if one exists.
     *
     * @param key the kit key
     * @return the matching kit
     */
    Optional<Kit> getKit(String key);

    /**
     * Returns every configured kit, sorted by {@link Kit#order()}.
     *
     * @return all kits
     */
    List<Kit> getKits();

    /**
     * Returns the kits visible to the given viewer: kits that are not hidden, and, when preview
     * permissions are required, that the viewer is permitted to preview.
     *
     * @param viewer the player viewing the kit listing
     * @return the kits visible to the viewer
     */
    List<Kit> getVisibleKits(Player viewer);

    /**
     * Creates and registers a new, empty kit with the given key.
     *
     * @param key the new kit's key
     * @return the created kit
     * @throws IllegalArgumentException if a kit with that key already exists, or the key is invalid
     */
    Kit createKit(String key);

    /**
     * Deletes the kit with the given key, unbinding any kit blocks bound to it.
     *
     * @param key the kit key
     * @return true if a kit was deleted
     */
    boolean deleteKit(String key);

    /**
     * Returns every configured kit category.
     *
     * @return all categories
     */
    List<KitCategory> getCategories();
}
