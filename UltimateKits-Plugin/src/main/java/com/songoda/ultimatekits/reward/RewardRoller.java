package com.songoda.ultimatekits.reward;

import com.songoda.ultimatekits.api.kit.KitItem;

import java.util.List;
import java.util.Random;

public final class RewardRoller {

    private final Random random;

    public RewardRoller(Random random) {
        this.random = random;
    }

    public List<KitItem> roll(List<KitItem> items) {
        return items.stream().filter(this::passes).toList();
    }

    private boolean passes(KitItem item) {
        return item.options().alwaysGiven() || random.nextInt(100) < item.options().chancePercent();
    }
}
