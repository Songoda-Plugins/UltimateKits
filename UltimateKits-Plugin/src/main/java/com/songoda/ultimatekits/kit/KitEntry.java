package com.songoda.ultimatekits.kit;

import com.songoda.ultimatekits.api.kit.KitAnimation;
import com.songoda.ultimatekits.api.kit.KitItem;
import net.vortexdevelopment.vinject.annotation.yaml.Key;
import net.vortexdevelopment.vinject.annotation.yaml.YamlId;
import org.bukkit.inventory.ItemStack;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public final class KitEntry {

    @YamlId
    private String key;

    @Key("Title")
    private String title;

    @Key("Delay")
    private long delay;

    @Key("Price")
    private Double price;

    @Key("Link")
    private String link;

    @Key("Hidden")
    private boolean hidden;

    @Key("Display Item")
    private ItemStack displayItem;

    @Key("Category")
    private String category;

    @Key("Animation")
    private KitAnimation animation = KitAnimation.NONE;

    @Key("Order")
    private int order;

    @Key("Items")
    private List<KitItem> items = new ArrayList<>();

    public static KitEntry forKey(String key) {
        KitEntry entry = new KitEntry();
        entry.key = key;
        return entry;
    }

    public String key() {
        return key;
    }

    public List<KitItem> items() {
        return items;
    }

    public KitDefinition toDefinition() {
        KitDefinition kit = new KitDefinition(key);
        if (title != null) {
            kit.setTitle(title);
        }
        kit.setDelaySeconds(delay);
        if (price != null) {
            kit.setPrice(BigDecimal.valueOf(price));
        } else if (link != null) {
            kit.setLink(link);
        }
        kit.setHidden(hidden);
        if (displayItem != null) {
            kit.setDisplayItem(displayItem);
        }
        if (category != null) {
            kit.setCategoryKey(category);
        }
        kit.setAnimation(animation == null ? KitAnimation.NONE : animation);
        kit.setOrder(order);
        kit.setItems(presentItems());
        return kit;
    }

    /**
     * Skips the nulls VInject produces for the bare {@code Items:} key of a kit without rewards.
     * Every other element is a reward by then: {@code KitDirectory} rejected the file otherwise.
     */
    private List<KitItem> presentItems() {
        if (items == null) {
            return List.of();
        }
        List<KitItem> present = new ArrayList<>(items.size());
        for (KitItem item : items) {
            if (item != null) {
                present.add(item);
            }
        }
        return present;
    }

    public void apply(KitDefinition kit) {
        title = kit.title().orElse(null);
        delay = kit.delaySeconds();
        price = kit.price().map(BigDecimal::doubleValue).orElse(null);
        link = kit.link().orElse(null);
        hidden = kit.hidden();
        displayItem = kit.displayItem().orElse(null);
        category = kit.categoryKey().orElse(null);
        animation = kit.animation();
        order = kit.order();
        items = new ArrayList<>(kit.items());
    }
}
