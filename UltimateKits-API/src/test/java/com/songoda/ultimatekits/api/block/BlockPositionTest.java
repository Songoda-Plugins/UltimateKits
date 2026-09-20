package com.songoda.ultimatekits.api.block;

import org.bukkit.Location;
import org.bukkit.World;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BlockPositionTest {

    @Mock
    private World world;

    @Test
    void equalPositionsAreEqual() {
        BlockPosition first = new BlockPosition("world", 1, 2, 3);
        BlockPosition second = new BlockPosition("world", 1, 2, 3);

        assertThat(first).isEqualTo(second).hasSameHashCodeAs(second);
    }

    @Test
    void differentPositionsAreNotEqual() {
        BlockPosition first = new BlockPosition("world", 1, 2, 3);
        BlockPosition second = new BlockPosition("world", 1, 2, 4);

        assertThat(first).isNotEqualTo(second);
    }

    @Test
    void ofLocationUsesWorldNameAndFlooredCoordinates() {
        when(world.getName()).thenReturn("skyblock");
        Location location = new Location(world, 1.9, 2.1, -3.4);

        BlockPosition position = BlockPosition.of(location);

        assertThat(position).isEqualTo(new BlockPosition("skyblock", 1, 2, -4));
    }
}
