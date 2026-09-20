package com.songoda.ultimatekits.kit;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class KitNamesTest {

    @ParameterizedTest
    @ValueSource(strings = {"tools", "better_tools", "kit-1", "a", "01234567890123456789012345678901"})
    void acceptsValidKeys(String key) {
        assertThat(KitNames.isValidKey(key)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "Tools", "better tools", "kit.1", "kit/1", "01234567890123456789012345678901x"})
    void rejectsInvalidKeys(String key) {
        assertThat(KitNames.isValidKey(key)).isFalse();
    }

    @Test
    void rejectsNullKey() {
        assertThat(KitNames.isValidKey(null)).isFalse();
    }

    @Test
    void normalizesCaseAndSpaces() {
        assertThat(KitNames.normalizeKey("  Better Tools ")).isEqualTo("better_tools");
    }

    @Test
    void normalizesRunsOfWhitespaceToASingleUnderscore() {
        assertThat(KitNames.normalizeKey("Better\t  Tools")).isEqualTo("better_tools");
    }

    @Test
    void derivesDisplayNameFromKey() {
        assertThat(KitNames.displayNameFor("better_tools")).isEqualTo("Better Tools");
    }

    @Test
    void derivesDisplayNameFromSingleWordKey() {
        assertThat(KitNames.displayNameFor("tools")).isEqualTo("Tools");
    }

    @Test
    void derivesDisplayNameFromEmptyKey() {
        assertThat(KitNames.displayNameFor("")).isEmpty();
    }
}
