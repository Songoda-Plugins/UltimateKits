package com.songoda.ultimatekits.api;

import com.songoda.core.vinject.annotation.Api;
import com.songoda.ultimatekits.UltimateKits;
import com.songoda.ultimatekits.api.block.KitBlockManager;
import com.songoda.ultimatekits.api.cooldown.CooldownManager;
import com.songoda.ultimatekits.api.give.KitGiver;
import com.songoda.ultimatekits.api.kit.KitManager;
import net.vortexdevelopment.vinject.annotation.lifecycle.OnDestroy;
import net.vortexdevelopment.vinject.annotation.lifecycle.PostConstruct;
import org.bukkit.plugin.ServicePriority;

@Api
public final class UltimateKitsApiImpl implements UltimateKitsApi {

    private final KitManager kits;
    private final KitBlockManager kitBlocks;
    private final CooldownManager cooldowns;
    private final KitGiver giver;
    private UltimateKits plugin;

    public UltimateKitsApiImpl(KitManager kits, KitBlockManager kitBlocks, CooldownManager cooldowns,
                               KitGiver giver) {
        this.kits = kits;
        this.kitBlocks = kitBlocks;
        this.cooldowns = cooldowns;
        this.giver = giver;
    }

    @PostConstruct
    void register(UltimateKits plugin) {
        this.plugin = plugin;
        UltimateKitsProvider.register(this);
        plugin.getServer().getServicesManager().register(UltimateKitsApi.class, this, plugin, ServicePriority.Normal);
    }

    @OnDestroy
    void unregister() {
        plugin.getServer().getServicesManager().unregister(UltimateKitsApi.class, this);
        UltimateKitsProvider.unregister();
    }

    @Override
    public KitManager kits() {
        return kits;
    }

    @Override
    public KitBlockManager kitBlocks() {
        return kitBlocks;
    }

    @Override
    public CooldownManager cooldowns() {
        return cooldowns;
    }

    @Override
    public KitGiver giver() {
        return giver;
    }
}
