package com.songoda.ultimatekits.kit;

import com.songoda.ultimatekits.api.kit.KitItem;
import com.songoda.ultimatekits.api.kit.RewardOptions;
import net.vortexdevelopment.vinject.config.serializer.YamlSerializerBase;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class KitItemSerializerTest {

    private static final String MARKER = "marked-item";

    private KitItemSerializer serializer;

    /**
     * Stands in for the Paper codec: it writes a fixed marker and reads back a fixed stack, so the
     * test asserts the serializer's YAML shape rather than Bukkit's item format.
     */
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

    private static final class MaterialIcons implements YamlSerializerBase<ItemStack> {
        @Override
        public Class<ItemStack> getTargetType() {
            return ItemStack.class;
        }

        @Override
        public Map<String, Object> serialize(ItemStack item) {
            return new LinkedHashMap<>(Map.of("Material", item.getType().name()));
        }

        @Override
        public ItemStack deserialize(Map<String, Object> map) {
            return new ItemStack(Material.valueOf(map.get("Material").toString()));
        }
    }

    @BeforeEach
    void setUp() {
        MockBukkit.mock();
        serializer = new KitItemSerializer(new MarkerCodec(), new MaterialIcons());
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void anItemRewardRoundTripsThroughTheCodec() {
        KitItem reward = new KitItem.ItemReward(new ItemStack(Material.STONE), RewardOptions.defaults());

        Map<String, Object> yaml = serializer.serialize(reward);

        assertThat(yaml).containsOnlyKeys("Item");
        KitItem read = serializer.deserialize(yaml);
        assertThat(read).isInstanceOf(KitItem.ItemReward.class);
        assertThat(((KitItem.ItemReward) read).item().getType()).isEqualTo(Material.DIAMOND_SWORD);
    }

    @Test
    void aCommandRewardRoundTrips() {
        KitItem reward = new KitItem.CommandReward("give {player} stone", RewardOptions.defaults());

        Map<String, Object> yaml = serializer.serialize(reward);

        assertThat(yaml).containsExactly(Map.entry("Command", "give {player} stone"));
        assertThat(serializer.deserialize(yaml)).isEqualTo(reward);
    }

    @Test
    void aMoneyRewardRoundTripsWithoutLosingPrecision() {
        KitItem reward = new KitItem.MoneyReward(new BigDecimal("12.50"), RewardOptions.defaults());

        Map<String, Object> yaml = serializer.serialize(reward);

        assertThat(yaml).containsOnlyKeys("Money");
        KitItem read = serializer.deserialize(yaml);
        assertThat(((KitItem.MoneyReward) read).amount()).isEqualByComparingTo("12.50");
    }

    @Test
    void defaultOptionsAreOmitted() {
        KitItem reward = new KitItem.CommandReward("say hi", RewardOptions.defaults());

        assertThat(serializer.serialize(reward)).doesNotContainKeys("Chance", "Display Item",
                "Display Name", "Display Lore");
    }

    @Test
    void aChanceIsWrittenWhenSet() {
        KitItem reward = new KitItem.CommandReward("say hi",
                new RewardOptions(25, Optional.empty(), Optional.empty(), Optional.empty()));

        Map<String, Object> yaml = serializer.serialize(reward);

        assertThat(yaml).containsEntry("Chance", 25);
        assertThat(serializer.deserialize(yaml).options().chancePercent()).isEqualTo(25);
    }

    @Test
    void displayOverridesRoundTrip() {
        RewardOptions options = new RewardOptions(0, Optional.of(new ItemStack(Material.BEACON)),
                Optional.of("<gold>Shiny"), Optional.of("<gray>Very shiny"));
        KitItem reward = new KitItem.CommandReward("say hi", options);

        Map<String, Object> yaml = serializer.serialize(reward);

        assertThat(yaml).containsKeys("Display Item", "Display Name", "Display Lore");
        RewardOptions read = serializer.deserialize(yaml).options();
        assertThat(read.displayItem()).map(ItemStack::getType).contains(Material.BEACON);
        assertThat(read.displayName()).contains("<gold>Shiny");
        assertThat(read.displayLore()).contains("<gray>Very shiny");
    }

    @Test
    void aMapWithNoRewardKeyIsRejected() {
        assertThatThrownBy(() -> serializer.deserialize(Map.of("Chance", 50)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void theEmptyMapOfAKitWithoutRewardsIsNotARewardAndNotAnError() {
        assertThat(serializer.deserialize(Map.of())).isNull();
    }
}
