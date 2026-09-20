package com.songoda.ultimatekits.reward;

import com.songoda.ultimatekits.api.kit.KitItem;
import com.songoda.ultimatekits.api.kit.RewardOptions;
import com.songoda.ultimatekits.kit.ItemCodec;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RewardBlobCodecTest {

    private static final String MARKER = "marked-item";

    private final RewardBlobCodec codec = new RewardBlobCodec(new MarkerCodec());

    @BeforeEach
    void setUp() {
        MockBukkit.mock();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void everyRewardKindSurvivesTheRoundTrip() {
        List<KitItem> rewards = List.of(
                new KitItem.ItemReward(new ItemStack(Material.DIAMOND_SWORD), RewardOptions.defaults()),
                new KitItem.CommandReward("give {player} bread", RewardOptions.defaults()),
                new KitItem.MoneyReward(new BigDecimal("12.50"), RewardOptions.defaults()));

        assertThat(codec.decode(codec.encode(rewards))).isEqualTo(rewards);
    }

    @Test
    void everyRewardOptionSurvivesTheRoundTrip() {
        RewardOptions options = new RewardOptions(25, Optional.of(new ItemStack(Material.DIAMOND_SWORD)),
                Optional.of("<gold>Bread"), Optional.of("<gray>Fresh"));
        List<KitItem> rewards = List.of(new KitItem.CommandReward("say hi", options));

        assertThat(codec.decode(codec.encode(rewards))).isEqualTo(rewards);
    }

    @Test
    void moneyKeepsItsScale() {
        List<KitItem> rewards = List.of(new KitItem.MoneyReward(new BigDecimal("12.50"), RewardOptions.defaults()));

        KitItem.MoneyReward restored = (KitItem.MoneyReward) codec.decode(codec.encode(rewards)).get(0);

        assertThat(restored.amount().toPlainString()).isEqualTo("12.50");
    }

    @Test
    void anEmptyRewardListRoundTrips() {
        assertThat(codec.decode(codec.encode(List.of()))).isEmpty();
    }

    @Test
    void aBlobFromAnotherFormatIsRefused() {
        byte[] blob = codec.encode(List.of(new KitItem.CommandReward("say hi", RewardOptions.defaults())));
        blob[3] = 9;

        assertThatThrownBy(() -> codec.decode(blob))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("unsupported pending reward format");
    }

    private static final class MarkerCodec implements ItemCodec {
        @Override
        public byte[] encode(ItemStack item) {
            return MARKER.getBytes(StandardCharsets.UTF_8);
        }

        @Override
        public ItemStack decode(byte[] bytes) {
            assertThat(new String(bytes, StandardCharsets.UTF_8)).isEqualTo(MARKER);
            return new ItemStack(Material.DIAMOND_SWORD);
        }
    }
}
