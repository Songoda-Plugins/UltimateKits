package com.songoda.ultimatekits.block.decor;

import com.songoda.core.vortexcore.text.hologram.Hologram;
import com.songoda.core.vortexcore.text.hologram.HologramManager;
import com.songoda.ultimatekits.api.block.BlockPosition;
import com.songoda.ultimatekits.api.block.KitBlock;
import com.songoda.ultimatekits.api.kit.Kit;
import com.songoda.ultimatekits.api.kit.KitManager;
import com.songoda.ultimatekits.config.HologramSettingsView;
import com.songoda.ultimatekits.economy.Economy;
import com.songoda.ultimatekits.gui.Texts;
import org.bukkit.Location;
import org.bukkit.Material;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * The floating text above a kit block. The core owns the entities and follows the chunk itself;
 * this only decides where the bottom line sits and what it says.
 */
public final class HologramDecor implements Decor {

    private static final String ID_PREFIX = "ultimatekits:";
    private static final double BASE_HEIGHT = 1.4;
    private static final double DISPLAY_ITEM_HEADROOM = 0.5;
    private static final double LOW_BLOCK_DROP = 0.3;

    private final KitManager kits;
    private final HologramSettingsView settings;
    private final Texts texts;
    private final Economy economy;
    private final Set<String> ids = new LinkedHashSet<>();

    public HologramDecor(KitManager kits, HologramSettingsView settings, Texts texts, Economy economy) {
        this.kits = kits;
        this.settings = settings;
        this.texts = texts;
        this.economy = economy;
    }

    @Override
    public boolean enabledFor(KitBlock block) {
        return block.decor().hologram();
    }

    @Override
    public void show(KitBlock block, Location location) {
        List<String> lines = lines(block);
        if (lines.isEmpty()) {
            hide(block);
            return;
        }
        Location anchor = anchor(block, location);
        Hologram existing = HologramManager.getHologram(id(block.position()));
        if (existing != null && anchor.equals(existing.getLocation())) {
            ids.add(id(block.position()));
            update(existing, lines);
            return;
        }
        if (existing != null) {
            HologramManager.removeHologram(existing);
        }
        HologramManager.createHologram(new Hologram(id(block.position()), anchor, lines));
        ids.add(id(block.position()));
    }

    @Override
    public void hide(KitBlock block) {
        remove(id(block.position()));
    }

    @Override
    public void refresh(KitBlock block) {
        Hologram existing = HologramManager.getHologram(id(block.position()));
        if (existing != null) {
            update(existing, lines(block));
        }
    }

    @Override
    public void hideAll() {
        List.copyOf(ids).forEach(this::remove);
    }

    private void remove(String id) {
        ids.remove(id);
        Hologram existing = HologramManager.getHologram(id);
        if (existing != null) {
            HologramManager.removeHologram(existing);
        }
    }

    private static void update(Hologram hologram, List<String> lines) {
        if (hologram.setLinesIfChanged(lines)) {
            hologram.update();
        }
    }

    private List<String> lines(KitBlock block) {
        Optional<Kit> kit = kits.getKit(block.kitKey());
        return kit.map(bound -> HologramLines.compose(settings.lines(), bound, block.type(), texts, economy))
                .orElseGet(List::of);
    }

    /**
     * Where the lowest line sits: above the block, out of the way of the floating item, and
     * lower again for the blocks that are not a full cube.
     */
    private static Location anchor(KitBlock block, Location location) {
        double height = BASE_HEIGHT;
        if (block.decor().displayItems()) {
            height += DISPLAY_ITEM_HEADROOM;
        }
        if (isLowBlock(location.getBlock().getType())) {
            height -= LOW_BLOCK_DROP;
        }
        return location.clone().add(0.5, height, 0.5);
    }

    private static boolean isLowBlock(Material material) {
        return material == Material.CHEST || material == Material.TRAPPED_CHEST
                || material == Material.ENDER_CHEST || material.name().endsWith("_SIGN");
    }

    private static String id(BlockPosition position) {
        return ID_PREFIX + position.worldName() + ":" + position.x() + ":" + position.y() + ":" + position.z();
    }
}
