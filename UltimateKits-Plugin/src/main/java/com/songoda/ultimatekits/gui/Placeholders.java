package com.songoda.ultimatekits.gui;

import com.songoda.core.vortexcore.text.MiniMessagePlaceholder;

/**
 * Fills placeholders into a language string literally. The core's own
 * {@code MiniMessagePlaceholder.replace} runs the value through {@code String.replaceAll}, which
 * reads a price like {@code $250} as a regular-expression group reference and throws.
 */
final class Placeholders {

    private Placeholders() {
    }

    static String apply(String text, MiniMessagePlaceholder... placeholders) {
        String result = text;
        for (MiniMessagePlaceholder placeholder : placeholders) {
            result = result.replace("<" + placeholder.getPlaceholder() + ">",
                    String.valueOf(placeholder.getValue()));
        }
        return result;
    }
}
