package com.songoda.ultimatekits.kit;

import com.songoda.ultimatekits.api.kit.Kit;
import com.songoda.ultimatekits.api.kit.KitAnimation;
import com.songoda.ultimatekits.api.kit.KitItem;
import org.bukkit.inventory.ItemStack;
import org.jspecify.annotations.NonNull;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class KitDefinition implements Kit {

    private final String key;

    private String title;
    private long delaySeconds;
    private BigDecimal price;
    private String link;
    private boolean hidden;
    private ItemStack displayItem;
    private String categoryKey;
    private KitAnimation animation = KitAnimation.NONE;
    private int order;
    private List<KitItem> items = List.of();

    public KitDefinition(String key) {
        this.key = Objects.requireNonNull(key, "key");
    }

    @Override
    public @NonNull String key() {
        return key;
    }

    @Override
    public @NonNull String displayName() {
        return title != null ? title : KitNames.displayNameFor(key);
    }

    @Override
    public @NonNull Optional<String> title() {
        return Optional.ofNullable(title);
    }

    public void setTitle(String title) {
        this.title = Objects.requireNonNull(title, "title");
    }

    public void clearTitle() {
        this.title = null;
    }

    @Override
    public long delaySeconds() {
        return delaySeconds;
    }

    public void setDelaySeconds(long seconds) {
        this.delaySeconds = seconds;
    }

    @Override
    public @NonNull Optional<BigDecimal> price() {
        return Optional.ofNullable(price);
    }

    public void setPrice(BigDecimal price) {
        this.price = Objects.requireNonNull(price, "price");
        this.link = null;
    }

    @Override
    public @NonNull Optional<String> link() {
        return Optional.ofNullable(link);
    }

    public void setLink(String link) {
        this.link = Objects.requireNonNull(link, "link");
        this.price = null;
    }

    public void clearSale() {
        this.price = null;
        this.link = null;
    }

    @Override
    public boolean hidden() {
        return hidden;
    }

    public void setHidden(boolean hidden) {
        this.hidden = hidden;
    }

    @Override
    public @NonNull Optional<ItemStack> displayItem() {
        return Optional.ofNullable(displayItem);
    }

    public void setDisplayItem(ItemStack item) {
        this.displayItem = Objects.requireNonNull(item, "item");
    }

    public void clearDisplayItem() {
        this.displayItem = null;
    }

    @Override
    public @NonNull Optional<String> categoryKey() {
        return Optional.ofNullable(categoryKey);
    }

    public void setCategoryKey(String key) {
        this.categoryKey = Objects.requireNonNull(key, "key");
    }

    public void clearCategory() {
        this.categoryKey = null;
    }

    @Override
    public @NonNull KitAnimation animation() {
        return animation;
    }

    public void setAnimation(KitAnimation animation) {
        this.animation = Objects.requireNonNull(animation, "animation");
    }

    @Override
    public int order() {
        return order;
    }

    public void setOrder(int order) {
        this.order = order;
    }

    @Override
    public @NonNull List<KitItem> items() {
        return items;
    }

    public void setItems(List<KitItem> items) {
        this.items = List.copyOf(items);
    }
}
