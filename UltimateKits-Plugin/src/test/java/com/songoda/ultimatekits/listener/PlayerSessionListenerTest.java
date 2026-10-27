package com.songoda.ultimatekits.listener;

import com.songoda.ultimatekits.cooldown.CooldownManagerImpl;
import com.songoda.ultimatekits.gui.admin.KitEditor;
import com.songoda.ultimatekits.reward.PendingRewardsImpl;
import net.kyori.adventure.text.Component;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.InOrder;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PlayerSessionListenerTest {

    private final CooldownManagerImpl cooldowns = mock(CooldownManagerImpl.class);
    private final PendingRewardsImpl pendingRewards = mock(PendingRewardsImpl.class);
    private final KitEditor editor = mock(KitEditor.class);
    private PlayerSessionListener listener;

    private ServerMock server;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        listener = new PlayerSessionListener(MockBukkit.createMockPlugin(), cooldowns, pendingRewards, Runnable::run, editor);
        when(cooldowns.load(any()))
                .thenReturn(CompletableFuture.completedFuture(null));
        when(pendingRewards.restore(any()))
                .thenReturn(CompletableFuture.completedFuture(null));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void joiningLoadsTheCooldownsAndPaysWhatTheLastSessionLeftOwed() {
        PlayerMock player = server.addPlayer("Ada");

        listener.onJoin(new PlayerJoinEvent(player, (Component) null));

        verify(cooldowns).load(player.getUniqueId());
        verify(pendingRewards).restore(player.getUniqueId());
        verify(pendingRewards).deliverAll(player);
    }

    @Test
    void aPlayerWhoLeftBeforeTheRestoreFinishedIsNotPaidIntoNothing() {
        PlayerMock player = server.addPlayer("Ada");
        List<Runnable> deferred = new ArrayList<>();
        PlayerSessionListener deferring =
                new PlayerSessionListener(MockBukkit.createMockPlugin(), cooldowns, pendingRewards, deferred::add, editor);

        deferring.onJoin(new PlayerJoinEvent(player, (Component) null));
        player.disconnect();
        deferred.forEach(Runnable::run);

        verify(pendingRewards, never()).deliverAll(player);
    }

    @Test
    void quittingPaysWhatIsOwedBeforeTheSessionIsDropped() {
        PlayerMock player = server.addPlayer("Ada");

        listener.onQuit(new PlayerQuitEvent(player, (Component) null,
                PlayerQuitEvent.QuitReason.DISCONNECTED));

        InOrder order = inOrder(pendingRewards, cooldowns);
        order.verify(pendingRewards).deliverAll(player);
        order.verify(pendingRewards).unload(player.getUniqueId());
        order.verify(cooldowns).unload(player.getUniqueId());
    }

    @Test
    void quittingRunsEverySessionCleanupEvenWhenOneThrows() {
        PlayerMock player = server.addPlayer("Ada");
        List<UUID> cleaned = new ArrayList<>();
        listener.addCleanup(playerId -> {
            throw new IllegalStateException("no");
        });
        listener.addCleanup(cleaned::add);

        listener.onQuit(new PlayerQuitEvent(player, (Component) null,
                PlayerQuitEvent.QuitReason.DISCONNECTED));

        assertThat(cleaned).containsExactly(player.getUniqueId());
    }

    @Test
    void quittingEndsTheAdminsEditorSession() {
        PlayerMock player = server.addPlayer("Ada");

        listener.onQuit(new PlayerQuitEvent(player, (Component) null,
                PlayerQuitEvent.QuitReason.DISCONNECTED));

        verify(editor).onSessionEnd(player.getUniqueId());
    }
}
