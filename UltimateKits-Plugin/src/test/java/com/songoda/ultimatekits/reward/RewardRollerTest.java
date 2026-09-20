package com.songoda.ultimatekits.reward;

import com.songoda.ultimatekits.api.kit.KitItem;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RewardRollerTest {

    @Test
    void chanceZeroAndHundredAlwaysPass() {
        Random random = mock(Random.class);
        when(random.nextInt(100)).thenReturn(99);
        RewardRoller roller = new RewardRoller(random);

        List<KitItem> items = List.of(Rewards.command("always", 0), Rewards.command("certain", 100));

        assertThat(roller.roll(items)).isEqualTo(items);
    }

    @Test
    void chanceAboveHundredAlwaysPasses() {
        Random random = mock(Random.class);
        when(random.nextInt(100)).thenReturn(99);

        assertThat(new RewardRoller(random).roll(List.of(Rewards.command("over", 150)))).hasSize(1);
    }

    @Test
    void chanceThirtyPassesOnlyWhenTheRollIsBelowIt() {
        Random random = mock(Random.class);
        when(random.nextInt(100)).thenReturn(29, 30, 0);
        RewardRoller roller = new RewardRoller(random);

        KitItem first = Rewards.command("first", 30);
        KitItem second = Rewards.command("second", 30);
        KitItem third = Rewards.command("third", 30);

        assertThat(roller.roll(List.of(first, second, third))).containsExactly(first, third);
    }

    @Test
    void chanceThirtyWithASeededRandomGivesTheExpectedSubset() {
        KitItem a = Rewards.command("a", 30);
        KitItem b = Rewards.command("b", 30);
        KitItem c = Rewards.command("c", 30);
        KitItem d = Rewards.command("d", 30);
        KitItem e = Rewards.command("e", 30);

        RewardRoller roller = new RewardRoller(new Random(3));

        assertThat(roller.roll(List.of(a, b, c, d, e))).containsExactly(c, e);
    }

    @Test
    void rollingAnEmptyListGivesNothing() {
        assertThat(new RewardRoller(new Random(1)).roll(List.of())).isEmpty();
    }
}
