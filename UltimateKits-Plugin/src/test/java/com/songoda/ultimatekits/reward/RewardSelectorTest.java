package com.songoda.ultimatekits.reward;

import com.songoda.ultimatekits.api.kit.Kit;
import com.songoda.ultimatekits.api.kit.KitItem;
import com.songoda.ultimatekits.kit.KitDefinition;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.OptionalInt;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RewardSelectorTest {

    private final Random selectionRandom = mock(Random.class);

    private RewardSelector selectorWith(Random rollRandom) {
        return new RewardSelector(new RewardRoller(rollRandom), selectionRandom);
    }

    private static Kit kitOf(KitItem... items) {
        KitDefinition kit = new KitDefinition("tools");
        kit.setItems(List.of(items));
        return kit;
    }

    @Test
    void failedRollsDoNotConsumeAnItemLimitSlot() {
        Random alwaysFails = mock(Random.class);
        when(alwaysFails.nextInt(100)).thenReturn(99);

        KitItem first = Rewards.command("first", 100);
        KitItem unlucky = Rewards.command("unlucky", 1);
        KitItem last = Rewards.command("last", 100);

        List<KitItem> selected = selectorWith(alwaysFails)
                .select(kitOf(first, unlucky, last), OptionalInt.of(2), 1);

        assertThat(selected).containsExactly(first, last);
    }

    @Test
    void anItemLimitLargerThanThePassingItemsReturnsThemAll() {
        KitItem first = Rewards.command("first", 100);
        KitItem second = Rewards.command("second", 100);

        List<KitItem> selected = selectorWith(new Random(1))
                .select(kitOf(first, second), OptionalInt.of(5), 1);

        assertThat(selected).containsExactly(first, second);
    }

    @Test
    void anItemLimitPicksThatManyOfThePassingItems() {
        KitItem first = Rewards.command("first", 100);
        KitItem second = Rewards.command("second", 100);
        KitItem third = Rewards.command("third", 100);

        List<KitItem> selected = selectorWith(new Random(1))
                .select(kitOf(first, second, third), OptionalInt.of(2), 1);

        assertThat(selected).hasSize(2).isSubsetOf(first, second, third);
    }

    @Test
    void noItemLimitReturnsEveryPassingItem() {
        KitItem first = Rewards.command("first", 100);
        KitItem second = Rewards.command("second", 100);

        assertThat(selectorWith(new Random(1)).select(kitOf(first, second), OptionalInt.empty(), 1))
                .containsExactly(first, second);
    }

    @Test
    void aMultiplierConcatenatesThatManyIndependentSelections() {
        KitItem first = Rewards.command("first", 50);
        KitItem second = Rewards.command("second", 50);

        Random rolls = mock(Random.class);
        when(rolls.nextInt(100)).thenReturn(0, 99, 99, 0, 0, 0);

        List<KitItem> selected = selectorWith(rolls).select(kitOf(first, second), OptionalInt.empty(), 3);

        assertThat(selected).containsExactly(first, second, first, second);
    }

    @Test
    void spinReturnsTheOnlyItemOfASingleItemKit() {
        KitItem only = Rewards.command("only", 5);
        when(selectionRandom.nextInt(5)).thenReturn(0);

        assertThat(selectorWith(new Random(1)).spin(kitOf(only))).isEqualTo(only);
    }

    @Test
    void spinWeighsByChanceAndTreatsZeroAsFullChance() {
        KitItem always = Rewards.command("always", 0);
        KitItem rare = Rewards.command("rare", 10);
        Kit kit = kitOf(always, rare);

        when(selectionRandom.nextInt(110)).thenReturn(99);
        assertThat(selectorWith(new Random(1)).spin(kit)).isEqualTo(always);

        when(selectionRandom.nextInt(110)).thenReturn(100);
        assertThat(selectorWith(new Random(1)).spin(kit)).isEqualTo(rare);
    }

    @Test
    void spinClampsAnOverHundredChanceToFullWeight() {
        KitItem overshoot = Rewards.command("overshoot", 150);
        KitItem full = Rewards.command("full", 100);
        Kit kit = kitOf(overshoot, full);

        when(selectionRandom.nextInt(200)).thenReturn(99);
        assertThat(selectorWith(new Random(1)).spin(kit)).isEqualTo(overshoot);

        when(selectionRandom.nextInt(200)).thenReturn(100);
        assertThat(selectorWith(new Random(1)).spin(kit)).isEqualTo(full);
    }

    @Test
    void spinOnAKitWithoutRewardsFailsWithTheKitKey() {
        assertThatThrownBy(() -> selectorWith(new Random(1)).spin(kitOf()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("tools");
    }

    @Test
    void spinAlmostNeverReturnsAnUnlikelyItemWithASeededRandom() {
        KitItem common = Rewards.command("common", 100);
        KitItem unlikely = Rewards.command("unlikely", 1);
        Kit kit = kitOf(common, unlikely);

        RewardSelector selector = new RewardSelector(new RewardRoller(new Random(5)), new Random(5));

        long unlikelyWins = java.util.stream.IntStream.range(0, 200)
                .filter(spin -> selector.spin(kit) == unlikely)
                .count();

        assertThat(unlikelyWins).isLessThan(10);
    }
}
