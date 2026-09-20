package com.songoda.ultimatekits.gui;

import com.songoda.core.vortexcore.text.MiniMessagePlaceholder;

import java.util.List;

/**
 * Reads the language file. Menus and their models go through this rather than through
 * {@code Lang} directly so they can be tested without a running server.
 */
public interface Texts {

    String text(String key, MiniMessagePlaceholder... placeholders);

    List<String> lines(String key, MiniMessagePlaceholder... placeholders);

    /**
     * Formats a duration the way the language file's time units spell it.
     */
    String time(long seconds);
}
