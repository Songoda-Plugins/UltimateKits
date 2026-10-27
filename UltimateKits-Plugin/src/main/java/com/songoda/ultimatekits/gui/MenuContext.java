package com.songoda.ultimatekits.gui;

import com.songoda.core.text.AdventureUtils;
import com.songoda.core.text.MiniMessagePlaceholder;
import com.songoda.core.utils.HeadUtils;
import com.songoda.ultimatekits.UltimateKits;
import org.bukkit.plugin.Plugin;
import com.songoda.ultimatekits.config.Settings;
import net.kyori.adventure.text.Component;

import java.util.Random;

/**
 * What every player menu needs to draw itself. Built once by the composition root.
 */
public record MenuContext(Plugin plugin, GuiStyle style, Texts texts, ItemText itemText) {

    public static MenuContext create(UltimateKits plugin, Settings settings) {
        Texts texts = new LangTexts();
        ItemText itemText = new AdventureItemText();
        return new MenuContext(plugin, new GuiStyle(settings, texts, itemText, HeadUtils::applyTexture, new Random()), texts, itemText);
    }

    /**
     * Every menu has its own title key (design 7, row 6).
     */
    public Component title(String key, MiniMessagePlaceholder... placeholders) {
        return AdventureUtils.formatComponent(texts.text(key, placeholders));
    }
}
