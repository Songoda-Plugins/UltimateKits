package com.songoda.ultimatekits.api.block;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;

import java.util.Optional;

/**
 * The location of a kit block, identified by world name rather than world UUID so it survives
 * the way admins expect a world to be identified: its folder name.
 *
 * @param worldName the name of the world
 * @param x the block's x coordinate
 * @param y the block's y coordinate
 * @param z the block's z coordinate
 */
public record BlockPosition(String worldName, int x, int y, int z) {

    /**
     * Returns the position of the given location, floored to whole block coordinates.
     *
     * @param location the location
     * @return the location's block position
     */
    public static BlockPosition of(Location location) {
        return new BlockPosition(location.getWorld().getName(), location.getBlockX(),
                location.getBlockY(), location.getBlockZ());
    }

    /**
     * Returns the position of the given block.
     *
     * @param block the block
     * @return the block's position
     */
    public static BlockPosition of(Block block) {
        return new BlockPosition(block.getWorld().getName(), block.getX(), block.getY(), block.getZ());
    }

    /**
     * Resolves this position to a location in the currently loaded world of the same name.
     *
     * @return the resolved location, or empty if no world with this name is loaded
     */
    public Optional<Location> toLocation() {
        World world = Bukkit.getWorld(worldName);
        if (world == null) {
            return Optional.empty();
        }
        return Optional.of(new Location(world, x, y, z));
    }

    /**
     * Resolves this position to a block in the currently loaded world of the same name.
     *
     * @return the resolved block, or empty if no world with this name is loaded
     */
    public Optional<Block> toBlock() {
        return toLocation().map(Location::getBlock);
    }
}
