package com.songoda.ultimatekits.hook;

import org.bukkit.entity.Player;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class PlaceholderApiLoreTest {

    private final Player viewer = mock(Player.class);

    @BeforeEach
    void setUp() {
        MockBukkit.mock();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void loreIsReturnedUnchangedWhenPlaceholderApiIsNotInstalled() {
        List<String> lore = List.of("Chance: 50%", "Belongs to %player_name%");

        List<String> result = PlaceholderApiLore.apply(lore, viewer);

        assertThat(result).isSameAs(lore);
    }
}
