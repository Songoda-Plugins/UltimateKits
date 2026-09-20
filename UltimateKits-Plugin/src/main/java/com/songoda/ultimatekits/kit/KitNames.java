package com.songoda.ultimatekits.kit;

import java.util.Arrays;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public final class KitNames {

    private static final Pattern VALID_KEY = Pattern.compile("^[a-z0-9_-]{1,32}$");
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");

    private KitNames() {
    }

    public static boolean isValidKey(String key) {
        return key != null && VALID_KEY.matcher(key).matches();
    }

    public static String normalizeKey(String input) {
        return WHITESPACE.matcher(input.trim()).replaceAll("_").toLowerCase(Locale.ROOT);
    }

    public static String displayNameFor(String key) {
        return Arrays.stream(key.split("_"))
                .map(KitNames::capitalize)
                .collect(Collectors.joining(" "));
    }

    private static String capitalize(String word) {
        if (word.isEmpty()) {
            return word;
        }
        return word.substring(0, 1).toUpperCase(Locale.ROOT) + word.substring(1).toLowerCase(Locale.ROOT);
    }
}
