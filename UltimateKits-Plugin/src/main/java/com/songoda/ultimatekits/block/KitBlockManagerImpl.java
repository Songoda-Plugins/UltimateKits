package com.songoda.ultimatekits.block;

import com.songoda.ultimatekits.api.block.BlockPosition;
import com.songoda.ultimatekits.api.block.DecorFlags;
import com.songoda.ultimatekits.api.block.KitBlock;
import com.songoda.ultimatekits.api.block.KitBlockManager;
import com.songoda.ultimatekits.api.block.KitBlockType;
import com.songoda.ultimatekits.persistence.WriteQueue;
import net.vortexdevelopment.vinject.annotation.component.Component;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

@Component
public final class KitBlockManagerImpl implements KitBlockManager {

    private static final Logger LOGGER = Logger.getLogger(KitBlockManagerImpl.class.getName());

    private final KitBlockRepository repository;
    private final WriteQueue writes;
    private final Map<BlockPosition, KitBlockEntity> blocks = new LinkedHashMap<>();
    private final List<KitBlockChangeListener> listeners = new CopyOnWriteArrayList<>();

    public KitBlockManagerImpl(KitBlockRepository repository, WriteQueue writes) {
        this.repository = repository;
        this.writes = writes;
    }

    /**
     * Reads every bound block from storage. Called once at plugin enable, but safe to call again:
     * listeners see the blocks they knew go away and the freshly read ones arrive.
     */
    public void loadAll() {
        List<KitBlockEntity> previous = List.copyOf(blocks.values());
        blocks.clear();
        previous.forEach(block -> notifyListeners(listener -> listener.onUnbound(block)));
        for (KitBlockEntity entity : repository.findAll()) {
            KitBlockEntity clash = blocks.put(entity.position(), entity);
            if (clash != null) {
                LOGGER.warning(() -> "Two kit block rows share the position " + entity.position()
                        + "; keeping the one bound to " + entity.kitKey() + " and ignoring "
                        + clash.kitKey());
            }
        }
        List.copyOf(blocks.values()).forEach(block -> notifyListeners(listener -> listener.onBound(block)));
    }

    public void addListener(KitBlockChangeListener listener) {
        listeners.add(listener);
    }

    @Override
    public Optional<KitBlock> getBlock(BlockPosition position) {
        return Optional.ofNullable(blocks.get(position));
    }

    @Override
    public Collection<KitBlock> getBlocks() {
        return List.copyOf(blocks.values());
    }

    @Override
    public Collection<KitBlock> getBlocks(String kitKey) {
        return blocks.values().stream()
                .filter(block -> block.kitKey().equals(kitKey))
                .map(KitBlock.class::cast)
                .toList();
    }

    @Override
    public KitBlock bind(BlockPosition position, String kitKey) {
        KitBlockEntity bound = blocks.get(position);
        if (bound == null) {
            KitBlockEntity created = KitBlockEntity.at(position, kitKey);
            blocks.put(position, created);
            save(created);
            notifyListeners(listener -> listener.onBound(created));
            return created;
        }
        bound.setKitKey(kitKey);
        bound.applyDefaults();
        save(bound);
        notifyListeners(listener -> listener.onChanged(bound));
        return bound;
    }

    @Override
    public boolean unbind(BlockPosition position) {
        KitBlockEntity removed = blocks.remove(position);
        if (removed == null) {
            return false;
        }
        writes.submit(() -> repository.delete(removed),
                () -> "Could not delete the kit block row " + removed.getId());
        notifyListeners(listener -> listener.onUnbound(removed));
        return true;
    }

    public void unbindAll(String kitKey) {
        for (KitBlock block : getBlocks(kitKey)) {
            unbind(block.position());
        }
    }

    public void setType(BlockPosition position, KitBlockType type) {
        change(position, block -> block.setType(type));
    }

    public void setDecor(BlockPosition position, DecorFlags flags) {
        change(position, block -> block.setDecor(flags));
    }

    private void change(BlockPosition position, Consumer<KitBlockEntity> mutation) {
        KitBlockEntity bound = blocks.get(position);
        if (bound == null) {
            return;
        }
        mutation.accept(bound);
        save(bound);
        notifyListeners(listener -> listener.onChanged(bound));
    }

    private void save(KitBlockEntity entity) {
        writes.submit(() -> repository.save(entity),
                () -> "Could not save the kit block at " + entity.position()
                        + "; it stays bound in memory for this session");
    }

    private void notifyListeners(Consumer<KitBlockChangeListener> event) {
        for (KitBlockChangeListener listener : new ArrayList<>(listeners)) {
            try {
                event.accept(listener);
            } catch (RuntimeException e) {
                LOGGER.log(Level.WARNING, e, () -> "A kit block listener threw while handling a change");
            }
        }
    }
}
