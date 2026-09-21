package com.songoda.ultimatekits.listener;

import com.songoda.core.vortexcore.vinject.annotation.RegisterReloadHook;
import com.songoda.ultimatekits.api.give.GiveRequest;
import com.songoda.ultimatekits.api.give.GiveResult;
import com.songoda.ultimatekits.api.give.GiveSource;
import com.songoda.ultimatekits.api.give.KitGiver;
import com.songoda.ultimatekits.api.kit.Kit;
import com.songoda.ultimatekits.api.kit.KitManager;
import com.songoda.ultimatekits.config.GeneralSettingsView;
import com.songoda.ultimatekits.kit.KitDefinition;
import net.kyori.adventure.text.Component;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.ArgumentCaptor;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class StarterKitListenerTest {

    private final KitManager kits = mock(KitManager.class);
    private final KitGiver giver = mock(KitGiver.class);
    private final GeneralSettingsView settings = mock(GeneralSettingsView.class);

    private ServerMock server;
    private Plugin plugin;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        plugin = MockBukkit.createMockPlugin();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void aFirstJoinIsGivenTheStarterKitOneTickLaterIgnoringInventorySpace() {
        Kit starter = new KitDefinition("starter");
        when(settings.starterKitKey()).thenReturn(Optional.of("starter"));
        when(kits.getKit("starter")).thenReturn(Optional.of(starter));
        StarterKitListener listener = new StarterKitListener(plugin, kits, giver, settings);
        PlayerMock player = server.addPlayer("Ada");

        listener.onJoin(new PlayerJoinEvent(player, (Component) null));
        verify(giver, never()).give(any());
        server.getScheduler().performTicks(2);

        ArgumentCaptor<GiveRequest> captor = ArgumentCaptor.forClass(GiveRequest.class);
        verify(giver).give(captor.capture());
        assertThat(captor.getValue())
                .isEqualTo(GiveRequest.forced(player, starter, GiveSource.STARTER).withIgnoreInventorySpace());
    }

    @Test
    void theReloadHookPriorityRunsAfterTheConfigDefaultOfTen() {
        int priority = StarterKitListener.class.getAnnotation(RegisterReloadHook.class).priority();

        assertThat(priority).isLessThan(10);
    }

    @Test
    void aPlayerWhoDisconnectsBeforeTheDelayedGiveRunsGetsNothingAndNothingThrows() {
        when(settings.starterKitKey()).thenReturn(Optional.of("starter"));
        when(kits.getKit("starter")).thenReturn(Optional.of(new KitDefinition("starter")));
        StarterKitListener listener = new StarterKitListener(plugin, kits, giver, settings);
        PlayerMock player = server.addPlayer("Ada");

        listener.onJoin(new PlayerJoinEvent(player, (Component) null));
        player.disconnect();
        server.getScheduler().performTicks(2);

        verify(giver, never()).give(any());
    }

    @Test
    void aRefusalFromAnotherPluginIsLogged() {
        Kit starter = new KitDefinition("starter");
        when(settings.starterKitKey()).thenReturn(Optional.of("starter"));
        when(kits.getKit("starter")).thenReturn(Optional.of(starter));
        when(giver.give(any())).thenReturn(new GiveResult.Refused(GiveResult.Reason.CANCELLED));
        List<String> warnings = new ArrayList<>();
        Logger logger = Logger.getLogger(StarterKitListener.class.getName());
        Handler handler = recording(warnings);
        logger.addHandler(handler);

        try {
            StarterKitListener listener = new StarterKitListener(plugin, kits, giver, settings);
            PlayerMock player = server.addPlayer("Ada");

            listener.onJoin(new PlayerJoinEvent(player, (Component) null));
            server.getScheduler().performTicks(2);

            assertThat(warnings).anyMatch(message -> message.contains("starter")
                    && message.contains("Ada") && message.contains("CANCELLED"));
        } finally {
            logger.removeHandler(handler);
        }
    }

    @Test
    void aReturningPlayerIsNotGivenTheStarterKit() {
        when(settings.starterKitKey()).thenReturn(Optional.of("starter"));
        when(kits.getKit("starter")).thenReturn(Optional.of(new KitDefinition("starter")));
        StarterKitListener listener = new StarterKitListener(plugin, kits, giver, settings);
        PlayerMock player = server.addPlayer("Ada");
        server.getPlayerList().addPlayer(player);

        listener.onJoin(new PlayerJoinEvent(player, (Component) null));
        server.getScheduler().performTicks(2);

        verify(giver, never()).give(any());
    }

    @Test
    void aMissingStarterKitGivesNothing() {
        when(settings.starterKitKey()).thenReturn(Optional.of("ghost"));
        when(kits.getKit("ghost")).thenReturn(Optional.empty());
        StarterKitListener listener = new StarterKitListener(plugin, kits, giver, settings);
        PlayerMock player = server.addPlayer("Ada");

        listener.onJoin(new PlayerJoinEvent(player, (Component) null));
        server.getScheduler().performTicks(2);

        verify(giver, never()).give(any());
    }

    @Test
    void anUnknownStarterKitWarnsOnceOnLoadAndOnceOnReloadButNeverOnJoin() {
        when(settings.starterKitKey()).thenReturn(Optional.of("ghost"));
        when(kits.getKit("ghost")).thenReturn(Optional.empty());
        List<String> warnings = new ArrayList<>();
        Logger logger = Logger.getLogger(StarterKitListener.class.getName());
        Handler handler = recording(warnings);
        logger.addHandler(handler);

        try {
            StarterKitListener listener = new StarterKitListener(plugin, kits, giver, settings);
            assertThat(warnings).hasSize(1);

            listener.onJoin(new PlayerJoinEvent(server.addPlayer("Ada"), (Component) null));
            listener.onJoin(new PlayerJoinEvent(server.addPlayer("Bob"), (Component) null));
            server.getScheduler().performTicks(2);
            assertThat(warnings).hasSize(1);

            listener.onReload();
            assertThat(warnings).hasSize(2);
        } finally {
            logger.removeHandler(handler);
        }
    }

    private static Handler recording(List<String> into) {
        return new Handler() {
            @Override
            public void publish(LogRecord record) {
                into.add(record.getMessage());
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        };
    }
}
