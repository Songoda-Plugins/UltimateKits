package com.songoda.ultimatekits.command;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import static org.assertj.core.api.Assertions.assertThat;

class TargetPlayersTest {

    private ServerMock server;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void allResolvesToEveryOnlinePlayer() {
        PlayerMock first = server.addPlayer("Ada");
        PlayerMock second = server.addPlayer("Grace");

        assertThat(TargetPlayers.resolve("all")).hasValueSatisfying(
                players -> assertThat(players).containsExactlyInAnyOrder(first, second));
    }

    @Test
    void allIsAcceptedInAnyCase() {
        assertThat(TargetPlayers.resolve("ALL")).isPresent();
    }

    @Test
    void aNameResolvesToThatPlayerAlone() {
        server.addPlayer("Ada");
        PlayerMock grace = server.addPlayer("Grace");

        assertThat(TargetPlayers.resolve("Grace")).hasValueSatisfying(
                players -> assertThat(players).containsExactly(grace));
    }

    @Test
    void anUnknownNameResolvesToNobody() {
        server.addPlayer("Ada");

        assertThat(TargetPlayers.resolve("Grace")).isEmpty();
    }

    @Test
    void allWithNobodyOnlineIsAnEmptyRecipientList() {
        assertThat(TargetPlayers.resolve("all")).hasValueSatisfying(
                players -> assertThat(players).isEmpty());
    }

    @Test
    void aPartialNameIsNotAccepted() {
        server.addPlayer("Grace");

        assertThat(TargetPlayers.resolve("Gra")).isEmpty();
    }
}
