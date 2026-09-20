package com.songoda.ultimatekits.api;

import com.songoda.core.vortexcore.vinject.annotation.Api;
import com.songoda.ultimatekits.api.block.KitBlockManager;
import com.songoda.ultimatekits.api.cooldown.CooldownManager;
import com.songoda.ultimatekits.api.give.KitGiver;
import com.songoda.ultimatekits.api.kit.KitManager;

@Api
public final class UltimateKitsApiImpl implements UltimateKitsApi {

    private final KitManager kits;
    private final KitBlockManager kitBlocks;
    private final CooldownManager cooldowns;
    private final KitGiver giver;

    public UltimateKitsApiImpl(KitManager kits, KitBlockManager kitBlocks, CooldownManager cooldowns,
                               KitGiver giver) {
        this.kits = kits;
        this.kitBlocks = kitBlocks;
        this.cooldowns = cooldowns;
        this.giver = giver;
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
