package com.songoda.ultimatekits.kit;

import com.songoda.ultimatekits.api.kit.KitAnimation;
import com.songoda.ultimatekits.api.kit.KitItem;
import com.songoda.ultimatekits.api.kit.RewardOptions;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The record a kit file really is. Everything an admin can configure has to survive the trip out
 * to YAML and back, and a hand-edited file has to survive the values VInject leaves behind.
 */
class KitEntryTest {

    private static final KitItem REWARD = new KitItem.CommandReward("say hi", RewardOptions.defaults());

    @BeforeEach
    void setUp() {
        MockBukkit.mock();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void everythingAnAdminCanConfigureSurvivesTheRoundTrip() {
        ItemStack icon = new ItemStack(Material.DIAMOND_PICKAXE);
        KitDefinition kit = new KitDefinition("tools");
        kit.setTitle("Better Tools");
        kit.setDelaySeconds(3600);
        kit.setPrice(new BigDecimal("12.50"));
        kit.setHidden(true);
        kit.setDisplayItem(icon);
        kit.setCategoryKey("gear");
        kit.setAnimation(KitAnimation.ROULETTE);
        kit.setOrder(4);
        kit.setItems(List.of(REWARD));

        KitDefinition restored = roundTrip(kit);

        assertThat(restored.key()).isEqualTo("tools");
        assertThat(restored.title()).contains("Better Tools");
        assertThat(restored.delaySeconds()).isEqualTo(3600);
        assertThat(restored.price()).hasValueSatisfying(
                price -> assertThat(price).isEqualByComparingTo("12.50"));
        assertThat(restored.link()).isEmpty();
        assertThat(restored.hidden()).isTrue();
        assertThat(restored.displayItem()).contains(icon);
        assertThat(restored.categoryKey()).contains("gear");
        assertThat(restored.animation()).isEqualTo(KitAnimation.ROULETTE);
        assertThat(restored.order()).isEqualTo(4);
        assertThat(restored.items()).containsExactly(REWARD);
    }

    @Test
    void aLinkKitRoundTripsAsALinkKit() {
        KitDefinition kit = new KitDefinition("tools");
        kit.setLink("https://example.invalid/tools");

        KitDefinition restored = roundTrip(kit);

        assertThat(restored.link()).contains("https://example.invalid/tools");
        assertThat(restored.price()).isEmpty();
        assertThat(restored.isBuyable()).isTrue();
    }

    @Test
    void aSingleUseDelaySurvivesAsWell() {
        KitDefinition kit = new KitDefinition("tools");
        kit.setDelaySeconds(-1);

        assertThat(roundTrip(kit).isSingleUse()).isTrue();
    }

    /**
     * Clearing a title, a category or a display item has to reach the file: an entry that was
     * written once already keeps its old values otherwise.
     */
    @Test
    void clearingAValueClearsItInAnEntryThatAlreadyHadOne() {
        KitDefinition configured = new KitDefinition("tools");
        configured.setTitle("Better Tools");
        configured.setCategoryKey("gear");
        configured.setDisplayItem(new ItemStack(Material.DIAMOND_PICKAXE));
        configured.setPrice(BigDecimal.TEN);
        KitEntry entry = KitEntry.forKey("tools");
        entry.apply(configured);

        KitDefinition cleared = new KitDefinition("tools");
        entry.apply(cleared);
        KitDefinition restored = entry.toDefinition();

        assertThat(restored.title()).isEmpty();
        assertThat(restored.categoryKey()).isEmpty();
        assertThat(restored.displayItem()).isEmpty();
        assertThat(restored.price()).isEmpty();
        assertThat(restored.isBuyable()).isFalse();
    }

    @Test
    void anEntryThatWasNeverConfiguredBecomesAPlainKit() {
        KitDefinition restored = KitEntry.forKey("plain").toDefinition();

        assertThat(restored.key()).isEqualTo("plain");
        assertThat(restored.title()).isEmpty();
        assertThat(restored.delaySeconds()).isZero();
        assertThat(restored.price()).isEmpty();
        assertThat(restored.link()).isEmpty();
        assertThat(restored.hidden()).isFalse();
        assertThat(restored.displayItem()).isEmpty();
        assertThat(restored.categoryKey()).isEmpty();
        assertThat(restored.animation()).isEqualTo(KitAnimation.NONE);
        assertThat(restored.order()).isZero();
        assertThat(restored.items()).isEmpty();
    }

    /**
     * A file with no {@code Animation} key at all, which is every kit written before the setting
     * existed and every one an admin trimmed by hand.
     */
    @Test
    void aMissingAnimationReadsAsNone() {
        KitEntry entry = KitEntry.forKey("tools");
        set(entry, "animation", null);

        assertThat(entry.toDefinition().animation()).isEqualTo(KitAnimation.NONE);
    }

    /**
     * VInject maps a bare {@code Items:} key to a list holding a null, and a partly hand-edited
     * list to one with a hole in it. Neither may reach the kit.
     */
    @Test
    void theNullsAnEmptyItemsKeyProducesAreDropped() {
        KitEntry entry = KitEntry.forKey("tools");
        set(entry, "items", Arrays.asList(null, REWARD, null));

        assertThat(entry.toDefinition().items()).containsExactly(REWARD);
    }

    @Test
    void anItemsKeyThatIsMissingEntirelyReadsAsNoRewards() {
        KitEntry entry = KitEntry.forKey("tools");
        set(entry, "items", null);

        assertThat(entry.items()).isNull();
        assertThat(entry.toDefinition().items()).isEmpty();
    }

    private static KitDefinition roundTrip(KitDefinition kit) {
        KitEntry entry = KitEntry.forKey(kit.key());
        entry.apply(kit);
        return entry.toDefinition();
    }

    /**
     * Mirrors what VInject does: it fills the fields reflectively, without the compiler checking.
     */
    private static void set(KitEntry entry, String name, Object value) {
        try {
            Field field = KitEntry.class.getDeclaredField(name);
            field.setAccessible(true);
            field.set(entry, value);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
