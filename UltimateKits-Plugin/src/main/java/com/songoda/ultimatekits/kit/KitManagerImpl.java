package com.songoda.ultimatekits.kit;

import com.songoda.ultimatekits.Permissions;
import com.songoda.ultimatekits.api.block.KitBlock;
import com.songoda.ultimatekits.api.block.KitBlockManager;
import com.songoda.ultimatekits.api.kit.Kit;
import com.songoda.ultimatekits.api.kit.KitCategory;
import com.songoda.ultimatekits.api.kit.KitManager;
import com.songoda.ultimatekits.category.CategoryManager;
import com.songoda.ultimatekits.config.GeneralSettingsView;
import net.vortexdevelopment.vinject.annotation.component.Component;
import org.bukkit.entity.Player;
import org.jspecify.annotations.NonNull;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

@Component
public final class KitManagerImpl implements KitManager {

    private static final Logger LOGGER = Logger.getLogger(KitManagerImpl.class.getName());

    private final KitDirectory directory;
    private final CategoryManager categories;
    private final KitBlockManager blocks;
    private final GeneralSettingsView settings;
    private final Map<String, KitDefinition> kits = new ConcurrentHashMap<>();
    private final List<KitDeletionListener> deletionListeners = new CopyOnWriteArrayList<>();
    private final List<KitChangeListener> changeListeners = new CopyOnWriteArrayList<>();

    public KitManagerImpl(KitDirectory directory, CategoryManager categories, KitBlockManager blocks,
                          GeneralSettingsView settings) {
        this.directory = directory;
        this.categories = categories;
        this.blocks = blocks;
        this.settings = settings;
        directory.load().forEach(kit -> kits.put(kit.key(), kit));
    }

    @Override
    public @NonNull Optional<Kit> getKit(@NonNull String key) {
        return getDefinition(key).map(Kit.class::cast);
    }

    public Optional<KitDefinition> getDefinition(String key) {
        return Optional.ofNullable(kits.get(key));
    }

    /**
     * The name to show for a kit key, falling back on the key itself so a message about a kit that
     * has just been deleted still names something the admin recognises.
     */
    public String displayNameOf(String key) {
        return getKit(key).map(Kit::displayName).orElse(key);
    }

    /**
     * Changes a kit and saves it in one step, so no caller can mutate a kit and forget the save.
     */
    public void update(String key, Consumer<KitDefinition> change) {
        getDefinition(key).ifPresent(kit -> {
            change.accept(kit);
            save(kit);
        });
    }

    @Override
    public @NonNull List<Kit> getKits() {
        return List.copyOf(ordered());
    }

    @Override
    public @NonNull List<Kit> getVisibleKits(@NonNull Player viewer) {
        return ordered().stream()
                .filter(kit -> !kit.hidden())
                .filter(kit -> mayPreview(viewer, kit))
                .map(Kit.class::cast)
                .toList();
    }

    @Override
    public @NonNull Kit createKit(@NonNull String key) {
        return createKit(key, kit -> {
        });
    }

    /**
     * Fills the new kit before it reaches storage, so a kit created with content is written once.
     */
    public Kit createKit(String key, Consumer<KitDefinition> content) {
        if (!KitNames.isValidKey(key)) {
            throw new KitCreationException(KitCreationException.Reason.INVALID_KEY, key);
        }
        if (kits.containsKey(key)) {
            throw new KitCreationException(KitCreationException.Reason.KIT_EXISTS, key);
        }
        if (directory.exists(key)) {
            throw new KitCreationException(KitCreationException.Reason.FILE_EXISTS, key);
        }
        KitDefinition kit = new KitDefinition(key);
        kit.setOrder(nextOrder());
        content.accept(kit);
        if (kits.putIfAbsent(key, kit) != null) {
            throw new KitCreationException(KitCreationException.Reason.KIT_EXISTS, key);
        }
        save(kit);
        return kit;
    }

    public void addDeletionListener(KitDeletionListener listener) {
        deletionListeners.add(listener);
    }

    public void addListener(KitChangeListener listener) {
        changeListeners.add(listener);
    }

    @Override
    public boolean deleteKit(@NonNull String key) {
        if (kits.remove(key) == null) {
            return false;
        }
        for (KitBlock block : List.copyOf(blocks.getBlocks(key))) {
            blocks.unbind(block.position());
        }
        directory.delete(key);
        for (KitDeletionListener listener : deletionListeners) {
            try {
                listener.onKitDeleted(key);
            } catch (RuntimeException e) {
                LOGGER.log(Level.WARNING, e, () -> "A kit deletion listener threw for kit " + key);
            }
        }
        return true;
    }

    @Override
    public @NonNull List<KitCategory> getCategories() {
        return categories.all();
    }

    /**
     * A kit pointing at a category that no longer exists counts as uncategorised, so deleting a
     * category never strands its kits outside both the category menu and the "other kits" bucket.
     */
    public Optional<KitCategory> categoryOf(Kit kit) {
        return kit.categoryKey().flatMap(categories::get);
    }

    public void deleteCategory(String categoryKey) {
        categories.delete(categoryKey);
        for (KitDefinition kit : List.copyOf(kits.values())) {
            if (kit.categoryKey().filter(categoryKey::equals).isPresent()) {
                kit.clearCategory();
                save(kit);
            }
        }
    }

    public void save(KitDefinition kit) {
        directory.save(kit);
        for (KitChangeListener listener : changeListeners) {
            try {
                listener.onKitChanged(kit.key());
            } catch (RuntimeException e) {
                LOGGER.log(Level.WARNING, e, () -> "A kit change listener threw for kit " + kit.key());
            }
        }
    }

    public void moveLeft(String key) {
        move(key, -1);
    }

    public void moveRight(String key) {
        move(key, 1);
    }

    private void move(String key, int offset) {
        List<KitDefinition> ordered = ordered();
        int index = indexOf(ordered, key);
        int target = index + offset;
        if (index < 0 || target < 0 || target >= ordered.size()) {
            return;
        }
        KitOrder.swap(ordered, index, target);
        save(ordered.get(index));
        save(ordered.get(target));
    }

    private static int indexOf(List<KitDefinition> ordered, String key) {
        for (int i = 0; i < ordered.size(); i++) {
            if (ordered.get(i).key().equals(key)) {
                return i;
            }
        }
        return -1;
    }

    /**
     * Design 7 row 1: previewing is free unless {@code Kits.Require Preview Permission} is on. The
     * hidden flag is not consulted - it keeps a kit out of the listing, not out of reach.
     */
    public boolean mayPreview(Player viewer, Kit kit) {
        return !settings.requirePreviewPermission() || viewer.hasPermission(Permissions.preview(kit));
    }

    private List<KitDefinition> ordered() {
        List<KitDefinition> ordered = new ArrayList<>(kits.values());
        ordered.sort(Comparator.comparingInt(KitDefinition::order).thenComparing(KitDefinition::key));
        return ordered;
    }

    private int nextOrder() {
        return kits.values().stream().mapToInt(KitDefinition::order).max().orElse(-1) + 1;
    }
}
