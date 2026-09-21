package com.songoda.ultimatekits.key;

import java.util.Optional;

/**
 * What a key item carries: the kit it opens, empty for an "any" key, and the definition it was
 * made from.
 */
public record KeyTag(Optional<String> kitKey, String definitionName) {

    public boolean opens(String kit) {
        return kitKey.isEmpty() || kitKey.get().equalsIgnoreCase(kit);
    }
}
