package com.songoda.ultimatekits.category;

import com.songoda.core.text.AdventureUtils;
import com.songoda.ultimatekits.api.kit.KitCategory;
import net.vortexdevelopment.vinject.annotation.component.Component;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.regex.Pattern;

@Component
public final class CategoryManager {

    private static final Pattern NON_KEY_CHARACTERS = Pattern.compile("[^A-Z0-9]+");

    private final CategoriesConfig config;

    public CategoryManager(CategoriesConfig config) {
        this.config = config;
    }

    public synchronized Optional<KitCategory> get(String key) {
        return Optional.ofNullable(config.categories().get(key));
    }

    public synchronized List<KitCategory> all() {
        return List.copyOf(config.categories().values());
    }

    public synchronized KitCategory create(String displayName) {
        String key = keyFor(displayName);
        if (config.categories().containsKey(key)) {
            throw new IllegalArgumentException("duplicate category key: " + key);
        }
        CategoryDefinition category = CategoryDefinition.of(key, displayName);
        config.categories().put(key, category);
        config.save();
        return category;
    }

    /**
     * Whether a category with this display name already exists. The name is reduced to a key
     * first, so "Donor  KITS" and "<gold>donor kits" are the same category, exactly as
     * {@link #create} would decide.
     */
    public synchronized boolean isTaken(String displayName) {
        try {
            return config.categories().containsKey(keyFor(displayName));
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    public synchronized void rename(String key, String displayName) {
        update(key, category -> category.setDisplayName(displayName));
    }

    public synchronized void setIcon(String key, ItemStack icon) {
        update(key, category -> category.setIcon(icon));
    }

    public synchronized void delete(String key) {
        if (config.categories().remove(key) != null) {
            config.save();
        }
    }

    public synchronized Optional<KitCategory> findByDisplayName(String plain) {
        String wanted = plainText(plain);
        return config.categories().values().stream()
                .filter(category -> plainText(category.displayName()).equals(wanted))
                .map(KitCategory.class::cast)
                .findFirst();
    }

    private void update(String key, Consumer<CategoryDefinition> change) {
        CategoryDefinition category = config.categories().get(key);
        if (category == null) {
            return;
        }
        change.accept(category);
        config.save();
    }

    private static String keyFor(String displayName) {
        String key = NON_KEY_CHARACTERS
                .matcher(plainText(displayName).toUpperCase(Locale.ROOT))
                .replaceAll("_");
        key = trimUnderscores(key);
        if (key.isEmpty()) {
            throw new IllegalArgumentException("category name has no usable characters");
        }
        return key;
    }

    private static String trimUnderscores(String key) {
        return key.replaceAll("^_+|_+$", "");
    }

    private static String plainText(String text) {
        return AdventureUtils.clear(text).trim().toLowerCase(Locale.ROOT);
    }
}
