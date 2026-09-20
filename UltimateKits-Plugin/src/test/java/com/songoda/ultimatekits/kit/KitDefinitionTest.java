package com.songoda.ultimatekits.kit;

import com.songoda.ultimatekits.api.kit.KitAnimation;
import com.songoda.ultimatekits.api.kit.KitItem;
import com.songoda.ultimatekits.api.kit.RewardOptions;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class KitDefinitionTest {

    private final KitDefinition kit = new KitDefinition("better_tools");

    @Test
    void displayNameFallsBackToTheDerivedName() {
        assertThat(kit.displayName()).isEqualTo("Better Tools");
    }

    @Test
    void titleOverridesTheDerivedDisplayName() {
        kit.setTitle("Starter Gear");

        assertThat(kit.displayName()).isEqualTo("Starter Gear");
        assertThat(kit.title()).contains("Starter Gear");
    }

    @Test
    void clearingTheTitleRestoresTheDerivedDisplayName() {
        kit.setTitle("Starter Gear");
        kit.clearTitle();

        assertThat(kit.title()).isEmpty();
        assertThat(kit.displayName()).isEqualTo("Better Tools");
    }

    @Test
    void settingAPriceClearsTheLink() {
        kit.setLink("https://store.example");
        kit.setPrice(BigDecimal.TEN);

        assertThat(kit.price()).contains(BigDecimal.TEN);
        assertThat(kit.link()).isEmpty();
    }

    @Test
    void settingALinkClearsThePrice() {
        kit.setPrice(BigDecimal.TEN);
        kit.setLink("https://store.example");

        assertThat(kit.link()).contains("https://store.example");
        assertThat(kit.price()).isEmpty();
    }

    @Test
    void clearSaleRemovesBothPriceAndLink() {
        kit.setPrice(BigDecimal.TEN);
        kit.clearSale();

        assertThat(kit.price()).isEmpty();
        assertThat(kit.link()).isEmpty();
        assertThat(kit.isBuyable()).isFalse();
    }

    @Test
    void isBuyableWithEitherAPriceOrALink() {
        kit.setPrice(BigDecimal.ONE);
        assertThat(kit.isBuyable()).isTrue();

        kit.setLink("https://store.example");
        assertThat(kit.isBuyable()).isTrue();
    }

    @Test
    void isSingleUseOnlyForANegativeDelay() {
        assertThat(kit.isSingleUse()).isFalse();

        kit.setDelaySeconds(60);
        assertThat(kit.isSingleUse()).isFalse();

        kit.setDelaySeconds(-1);
        assertThat(kit.isSingleUse()).isTrue();
    }

    @Test
    void defaultsAreNoAnimationNoCategoryAndNoItems() {
        assertThat(kit.animation()).isEqualTo(KitAnimation.NONE);
        assertThat(kit.categoryKey()).isEmpty();
        assertThat(kit.displayItem()).isEmpty();
        assertThat(kit.items()).isEmpty();
        assertThat(kit.hidden()).isFalse();
        assertThat(kit.order()).isZero();
    }

    @Test
    void itemsAreStoredInInsertionOrderAndNotMutableFromOutside() {
        KitItem first = new KitItem.CommandReward("say one", RewardOptions.defaults());
        KitItem second = new KitItem.MoneyReward(BigDecimal.ONE, RewardOptions.defaults());
        List<KitItem> source = new java.util.ArrayList<>(List.of(first, second));

        kit.setItems(source);
        source.clear();

        assertThat(kit.items()).containsExactly(first, second);
    }

    @Test
    void categoryAndAnimationAreSettableAndClearable() {
        kit.setCategoryKey("weapons");
        kit.setAnimation(KitAnimation.ROULETTE);
        kit.setHidden(true);
        kit.setOrder(4);

        assertThat(kit.categoryKey()).contains("weapons");
        assertThat(kit.animation()).isEqualTo(KitAnimation.ROULETTE);
        assertThat(kit.hidden()).isTrue();
        assertThat(kit.order()).isEqualTo(4);

        kit.clearCategory();
        assertThat(kit.categoryKey()).isEmpty();
    }
}
