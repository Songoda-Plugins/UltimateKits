package com.songoda.ultimatekits.gui;

import com.songoda.core.text.MiniMessagePlaceholder;

final class Placeholders {

    private Placeholders() {
    }

    static String apply(String text, MiniMessagePlaceholder... placeholders) {
        String result = text;
        for (MiniMessagePlaceholder placeholder : placeholders) {
            result = placeholder.replace(result);
        }
        return result;
    }
}
