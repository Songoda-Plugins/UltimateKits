package com.songoda.ultimatekits.block.decor;

import com.songoda.core.vortexcore.text.MiniMessagePlaceholder;
import com.songoda.ultimatekits.api.block.KitBlockType;
import com.songoda.ultimatekits.api.kit.Kit;
import com.songoda.ultimatekits.economy.Economy;
import com.songoda.ultimatekits.gui.Texts;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Turns the configured hologram layout into the lines shown above a kit block. Design 7 row 9:
 * the layout speaks in {@code <title>}, {@code <action>} and {@code <preview>}; anything else is
 * kept as the admin wrote it.
 */
public final class HologramLines {

    private static final String TITLE = "<title>";
    private static final String ACTION = "<action>";
    private static final String PREVIEW = "<preview>";

    private HologramLines() {
    }

    public static List<String> compose(List<String> layout, Kit kit, KitBlockType type, Texts texts,
                                       Economy economy) {
        String title = texts.text("Hologram.Title", new MiniMessagePlaceholder("kit", kit.displayName()));
        String action = actionLine(kit, type, texts, economy);
        String preview = previewLine(type, texts);
        List<String> lines = new ArrayList<>();
        for (String line : layout) {
            String composed = line.replace(TITLE, title).replace(ACTION, action).replace(PREVIEW, preview);
            if (!composed.isBlank()) {
                lines.add(composed);
            }
        }
        return List.copyOf(lines);
    }

    private static String actionLine(Kit kit, KitBlockType type, Texts texts, Economy economy) {
        if (type == KitBlockType.CRATE) {
            return texts.text("Hologram.Key");
        }
        if (type != KitBlockType.CLAIM) {
            return "";
        }
        if (kit.link().isPresent()) {
            return texts.text("Hologram.Link");
        }
        return kit.salePrice()
                .map(price -> buyLine(price, texts, economy))
                .orElseGet(() -> texts.text("Hologram.Claim"));
    }

    /**
     * The price goes in through the language layer, never through
     * {@code MiniMessagePlaceholder.replace}, which reads a {@code $} in it as a group reference.
     */
    private static String buyLine(BigDecimal price, Texts texts, Economy economy) {
        return texts.text("Hologram.Buy", new MiniMessagePlaceholder("price", economy.format(price)));
    }

    /**
     * On a preview block either button previews; on the others the left click claims or opens a
     * crate, so only the right one is offered.
     */
    private static String previewLine(KitBlockType type, Texts texts) {
        return texts.text(type == KitBlockType.PREVIEW
                ? "Hologram.Preview Any Click"
                : "Hologram.Preview Right Click");
    }
}
