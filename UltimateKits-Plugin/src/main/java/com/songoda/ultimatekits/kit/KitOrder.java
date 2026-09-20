package com.songoda.ultimatekits.kit;

import java.util.Collections;
import java.util.List;

public final class KitOrder {

    private KitOrder() {
    }

    public static void swap(List<KitDefinition> ordered, int indexA, int indexB) {
        if (indexA == indexB || !isInRange(ordered, indexA) || !isInRange(ordered, indexB)) {
            return;
        }
        KitDefinition a = ordered.get(indexA);
        KitDefinition b = ordered.get(indexB);
        int order = a.order();
        a.setOrder(b.order());
        b.setOrder(order);
        Collections.swap(ordered, indexA, indexB);
    }

    private static boolean isInRange(List<KitDefinition> kits, int index) {
        return index >= 0 && index < kits.size();
    }
}
