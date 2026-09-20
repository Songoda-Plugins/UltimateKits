package com.songoda.ultimatekits.reward;

import com.songoda.ultimatekits.api.kit.Kit;
import com.songoda.ultimatekits.api.kit.KitItem;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.OptionalInt;
import java.util.Random;

public final class RewardSelector {

    private static final int FULL_WEIGHT = 100;

    private final RewardRoller roller;
    private final Random random;

    public RewardSelector(RewardRoller roller, Random random) {
        this.roller = roller;
        this.random = random;
    }

    public List<KitItem> select(Kit kit, OptionalInt itemLimit, int multiplier) {
        List<KitItem> selected = new ArrayList<>();
        for (int run = 0; run < multiplier; run++) {
            selected.addAll(selectOnce(kit.items(), itemLimit));
        }
        return List.copyOf(selected);
    }

    public KitItem spin(Kit kit) {
        List<KitItem> items = kit.items();
        if (items.isEmpty()) {
            throw new IllegalArgumentException("Kit " + kit.key() + " has no rewards to spin for");
        }
        int roll = random.nextInt(items.stream().mapToInt(RewardSelector::weightOf).sum());
        for (KitItem item : items) {
            roll -= weightOf(item);
            if (roll < 0) {
                return item;
            }
        }
        return items.get(items.size() - 1);
    }

    private List<KitItem> selectOnce(List<KitItem> items, OptionalInt itemLimit) {
        List<KitItem> passed = roller.roll(items);
        if (itemLimit.isEmpty() || passed.size() <= itemLimit.getAsInt()) {
            return passed;
        }
        List<KitItem> shuffled = new ArrayList<>(passed);
        Collections.shuffle(shuffled, random);
        return shuffled.subList(0, itemLimit.getAsInt());
    }

    private static int weightOf(KitItem item) {
        int chance = item.options().chancePercent();
        return chance <= 0 ? FULL_WEIGHT : Math.min(chance, FULL_WEIGHT);
    }
}
