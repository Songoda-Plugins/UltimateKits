package com.songoda.ultimatekits.kit;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class KitOrderTest {

    private static KitDefinition kit(String key, int order) {
        KitDefinition kit = new KitDefinition(key);
        kit.setOrder(order);
        return kit;
    }

    @Test
    void swapExchangesOrderValuesAndPositions() {
        List<KitDefinition> kits = new ArrayList<>(List.of(kit("a", 0), kit("b", 1), kit("c", 2)));

        KitOrder.swap(kits, 0, 1);

        assertThat(kits).extracting(KitDefinition::key).containsExactly("b", "a", "c");
        assertThat(kits).extracting(KitDefinition::order).containsExactly(0, 1, 2);
    }

    @Test
    void swapIgnoresIndexesOutsideTheList() {
        List<KitDefinition> kits = new ArrayList<>(List.of(kit("a", 0), kit("b", 1)));

        KitOrder.swap(kits, 0, 2);
        KitOrder.swap(kits, -1, 1);

        assertThat(kits).extracting(KitDefinition::key).containsExactly("a", "b");
    }

    @Test
    void swapWithItselfChangesNothing() {
        List<KitDefinition> kits = new ArrayList<>(List.of(kit("a", 7)));

        KitOrder.swap(kits, 0, 0);

        assertThat(kits.get(0).order()).isEqualTo(7);
    }

}
