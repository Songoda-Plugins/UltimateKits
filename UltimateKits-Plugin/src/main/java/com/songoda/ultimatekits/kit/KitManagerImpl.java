package com.songoda.ultimatekits.kit;

import com.songoda.ultimatekits.api.block.KitBlock;
import com.songoda.ultimatekits.api.block.KitBlockManager;
import com.songoda.ultimatekits.api.kit.Kit;
import com.songoda.ultimatekits.api.kit.KitCategory;
import com.songoda.ultimatekits.api.kit.KitManager;
import com.songoda.ultimatekits.category.CategoryManager;
import com.songoda.ultimatekits.config.GeneralSettingsView;
import net.vortexdevelopment.vinject.annotation.component.Component;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

@Component
public final class KitManagerImpl implements KitManager {

    private static final String PREVIEW_PERMISSION = "ultimatekits.preview.";
    private static final Logger LOGGER = Logger.getLogger(KitManagerImpl.class.getName());

    private final KitDirectory directory;
    private final CategoryManager categories;
    private final KitBlockManager blocks;
    private final GeneralSettingsView settings;
    private final Map<String, KitDefinition> kits = new LinkedHashMap<>();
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
    public Optional<Kit> getKit(String key) {
        return getDefinition(key).map(Kit.class::cast);
    }

    public Optional<KitDefinition> getDefinition(String key) {
        return Optional.ofNullable(kits.get(key));
    }

    @Override
    public List<Kit> getKits() {
        return List.copyOf(ordered());
    }

    @Override
    public List<Kit> getVisibleKits(Player viewer) {
        return ordered().stream()
                .filter(kit -> !kit.hidden())
                .filter(kit -> mayPreview(viewer, kit))
                .map(Kit.class::cast)
                .toList();
    }

    @Override
    public Kit createKit(String key) {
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
        kits.put(key, kit);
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
    public boolean deleteKit(String key) {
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
    public List<KitCategory> getCategories() {
        return categories.all();
    }

    /**
     * A kit pointing at a category that no longer exists counts as uncategorised, so deleting a
     * category never strands its kits outside both the category menu and the "other kits" bucket.
     */
    public Optional<KitCategory> categoryOf(Kit kit) {
        return kit.categoryKey().flatMap(categories::get);
    }

    public List<Kit> getUncategorisedKits() {
        return ordered().stream()
                .filter(kit -> categoryOf(kit).isEmpty())
                .map(Kit.class::cast)
                .toList();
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

    private boolean mayPreview(Player viewer, KitDefinition kit) {
        return !settings.requirePreviewPermission() || viewer.hasPermission(PREVIEW_PERMISSION + kit.key());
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
