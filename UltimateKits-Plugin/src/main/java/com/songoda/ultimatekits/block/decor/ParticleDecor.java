package com.songoda.ultimatekits.block.decor;

import com.songoda.core.compatibility.folia.SchedulerTask;
import com.songoda.core.compatibility.folia.SchedulerUtils;
import com.songoda.ultimatekits.Regions;
import com.songoda.ultimatekits.api.block.KitBlock;
import com.songoda.ultimatekits.config.ParticleSettingsView;
import org.bukkit.Location;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.function.Supplier;

/**
 * The particle burst around a kit block. Particles are drawn, never kept, so there is nothing to
 * show or hide - only the one task that spends every fifth tick on the blocks that are active.
 */
public final class ParticleDecor implements Decor {

    private static final int INTERVAL_TICKS = 5;
    private static final double SPREAD = 0.5;

    private final Plugin plugin;
    private final ParticleSettingsView settings;

    private @Nullable SchedulerTask task;

    public ParticleDecor(Plugin plugin, ParticleSettingsView settings) {
        this.plugin = plugin;
        this.settings = settings;
    }

    @Override
    public boolean enabledFor(KitBlock block) {
        return block.decor().particles();
    }

    @Override
    public void show(KitBlock block, Location location) {
    }

    @Override
    public void hide(KitBlock block) {
    }

    @Override
    public void refresh(KitBlock block) {
    }

    @Override
    public void hideAll() {
    }

    @Override
    public void start(Supplier<Collection<KitBlock>> active) {
        task = SchedulerUtils.runTaskTimer(plugin, () -> spawnAll(active.get()), INTERVAL_TICKS, INTERVAL_TICKS);
    }

    @Override
    public void stop() {
        if (task != null) {
            SchedulerUtils.cancelTask(task);
            task = null;
        }
    }

    private void spawnAll(Collection<KitBlock> active) {
        for (KitBlock block : active) {
            if (enabledFor(block)) {
                block.position().toLocation().ifPresent(location -> Regions.run(plugin, location, () -> spawn(location)));
            }
        }
    }

    private void spawn(Location location) {
        Location centre = location.clone().add(0.5, 1.5, 0.5);
        centre.getWorld().spawnParticle(settings.type(), centre, settings.amount(), SPREAD, SPREAD, SPREAD, 0);
    }
}
