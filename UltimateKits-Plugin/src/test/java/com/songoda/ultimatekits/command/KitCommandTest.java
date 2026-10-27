package com.songoda.ultimatekits.command;

import com.songoda.core.text.MiniMessagePlaceholder;
import com.songoda.core.text.lang.Lang;
import com.songoda.ultimatekits.Permissions;
import com.songoda.ultimatekits.api.give.GiveRequest;
import com.songoda.ultimatekits.api.give.GiveResult;
import com.songoda.ultimatekits.api.give.GiveSource;
import com.songoda.ultimatekits.api.give.KitGiver;
import com.songoda.ultimatekits.api.kit.Kit;
import com.songoda.ultimatekits.api.kit.KitManager;
import com.songoda.ultimatekits.gui.Menus;
import com.songoda.ultimatekits.kit.KitDefinition;
import com.songoda.ultimatekits.reward.GiveMessages;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class KitCommandTest {

    private final KitManager kits = mock(KitManager.class);
    private final KitGiver giver = mock(KitGiver.class);
    private final GiveMessages messages = mock(GiveMessages.class);
    private final Menus menus = mock(Menus.class);
    private final KitCommand command = new KitCommand(mock(Plugin.class), kits, giver, messages, menus);
    private final Kit kit = new KitDefinition("tools");

    private ServerMock server;
    private MockedStatic<Lang> lang;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        lang = mockStatic(Lang.class);
    }

    @AfterEach
    void tearDown() {
        lang.close();
        MockBukkit.unmock();
    }

    @Test
    void theBareCommandOpensTheKitMenuForAPlayer() {
        PlayerMock player = server.addPlayer("Ada");

        command.usage(player);

        verify(menus).openKits(player);
    }

    @Test
    void theBareCommandTellsTheConsoleHowToUseIt() {
        CommandSender console = server.getConsoleSender();

        command.usage(console);

        verifyNoInteractions(menus);
        lang.verify(() -> Lang.send(console, "Commands.Kit Usage"));
    }

    /**
     * The command takes the same route as the selector and a kit block, so a kit the player may
     * only buy opens the buy flow instead of being refused for a missing claim permission.
     */
    @Test
    void aClaimTakesTheSameRouteAsEveryOtherClaim() {
        PlayerMock player = server.addPlayer("Ada");

        command.claim(player, kit);

        verify(menus).claimOrBuy(player, kit);
        verifyNoInteractions(giver, messages);
    }

    @Test
    void theConsoleCannotClaimAKit() {
        CommandSender console = mock(CommandSender.class);

        command.claim(console, kit);

        verifyNoInteractions(giver);
        lang.verify(() -> Lang.send(console, "Commands.Players Only"));
    }

    @Test
    void anUnresolvedKitIsAnsweredInsteadOfClaimed() {
        PlayerMock player = server.addPlayer("Ada");

        command.claim(player, null);

        verifyNoInteractions(giver);
        lang.verify(() -> Lang.send(player, "Commands.No Such Kit"));
    }

    @Test
    void givingToEveryoneSendsOneSummaryMessageHoweverManyPlayersAreOnline() {
        PlayerMock first = server.addPlayer("Ada");
        PlayerMock second = server.addPlayer("Grace");
        CommandSender admin = admin();
        GiveResult given = new GiveResult.Given(List.of());
        when(giver.give(any())).thenReturn(given);

        command.giveTo(admin, kit, "all");

        ArgumentCaptor<GiveRequest> requests = ArgumentCaptor.forClass(GiveRequest.class);
        verify(giver, times(2)).give(requests.capture());
        assertThat(requests.getAllValues()).extracting(GiveRequest::player)
                .containsExactlyInAnyOrder(first, second);
        assertThat(requests.getAllValues()).allMatch(GiveRequest::ignoreCooldown);
        assertThat(requests.getAllValues()).allMatch(request -> request.source() == GiveSource.COMMAND);
        verify(messages).send(first, kit, GiveSource.COMMAND, given);
        verify(messages).send(second, kit, GiveSource.COMMAND, given);
        lang.verify(() -> Lang.send(eq(admin), eq("Commands.Kit Given All"),
                any(MiniMessagePlaceholder.class), any(MiniMessagePlaceholder.class)));
        lang.verifyNoMoreInteractions();
    }

    @Test
    void aRecipientWhoCouldNotReceiveTheKitIsToldAndIsNotCountedAsGiven() {
        PlayerMock full = server.addPlayer("Ada");
        PlayerMock empty = server.addPlayer("Grace");
        CommandSender admin = admin();
        GiveResult refused = new GiveResult.Refused(GiveResult.Reason.NO_SPACE);
        GiveResult given = new GiveResult.Given(List.of());
        when(giver.give(any())).thenAnswer(invocation ->
                invocation.<GiveRequest>getArgument(0).player().equals(full) ? refused : given);

        command.giveTo(admin, kit, "all");

        verify(messages).send(full, kit, GiveSource.COMMAND, refused);
        verify(messages).send(empty, kit, GiveSource.COMMAND, given);
        lang.verify(() -> Lang.send(eq(admin), eq("Commands.Kit Given Some"),
                any(MiniMessagePlaceholder.class), any(MiniMessagePlaceholder.class),
                any(MiniMessagePlaceholder.class)));
        lang.verifyNoMoreInteractions();
    }

    @Test
    void givingToOnePlayerNamesThatPlayerOnce() {
        PlayerMock grace = server.addPlayer("Grace");
        CommandSender admin = admin();
        when(giver.give(any())).thenReturn(new GiveResult.Given(List.of()));

        command.giveTo(admin, kit, "Grace");

        ArgumentCaptor<GiveRequest> request = ArgumentCaptor.forClass(GiveRequest.class);
        verify(giver).give(request.capture());
        assertThat(request.getValue().player()).isEqualTo(grace);
        lang.verify(() -> Lang.send(eq(admin), eq("Commands.Kit Given"),
                any(MiniMessagePlaceholder.class), any(MiniMessagePlaceholder.class)));
        lang.verifyNoMoreInteractions();
    }

    @Test
    void aSingleRecipientWhoWasRefusedIsNotReportedAsGiven() {
        server.addPlayer("Grace");
        CommandSender admin = admin();
        when(giver.give(any())).thenReturn(new GiveResult.Refused(GiveResult.Reason.NO_SPACE));

        command.giveTo(admin, kit, "Grace");

        lang.verify(() -> Lang.send(eq(admin), eq("Commands.Kit Not Given"),
                any(MiniMessagePlaceholder.class), any(MiniMessagePlaceholder.class)));
        lang.verifyNoMoreInteractions();
    }

    @Test
    void givingToAnUnknownPlayerGivesNothing() {
        CommandSender admin = admin();

        command.giveTo(admin, kit, "Grace");

        verify(giver, never()).give(any());
        lang.verify(() -> Lang.send(eq(admin), eq("Commands.Unknown Player"),
                any(MiniMessagePlaceholder.class)));
    }

    @Test
    void givingAKitToAnotherPlayerNeedsTheAdminPermission() {
        CommandSender sender = mock(CommandSender.class);

        command.giveTo(sender, kit, "all");

        verifyNoInteractions(giver);
        lang.verify(() -> Lang.send(sender, "Commands.No Permission"));
    }

    @Test
    void aPlayerIsOnlySuggestedTheKitsThatAreVisibleToThem() {
        PlayerMock player = server.addPlayer("Ada");
        when(kits.getKits()).thenReturn(List.of(kit, new KitDefinition("starter")));
        when(kits.getVisibleKits(player)).thenReturn(List.of(kit));

        assertThat(command.completeKit(player)).containsExactly("tools");
    }

    @Test
    void anAdminIsSuggestedEveryKitIncludingTheHiddenOnes() {
        PlayerMock player = server.addPlayer("Ada");
        player.addAttachment(MockBukkit.createMockPlugin(), Permissions.ADMIN, true);
        when(kits.getKits()).thenReturn(List.of(kit, new KitDefinition("starter")));

        assertThat(command.completeKit(player)).containsExactly("tools", "starter");
        verify(kits, never()).getVisibleKits(any());
    }

    @Test
    void theConsoleIsSuggestedEveryKit() {
        CommandSender console = mock(CommandSender.class);
        when(kits.getKits()).thenReturn(List.of(kit, new KitDefinition("starter")));

        assertThat(command.completeKit(console)).containsExactly("tools", "starter");
    }

    @Test
    void onlyAnAdminIsSuggestedRecipients() {
        PlayerMock player = server.addPlayer("Ada");

        assertThat(command.completeTarget(player)).isEmpty();
        assertThat(command.completeTarget(admin())).contains(TargetPlayers.ALL, "Ada");
    }

    private CommandSender admin() {
        CommandSender admin = mock(CommandSender.class);
        when(admin.hasPermission(Permissions.ADMIN)).thenReturn(true);
        return admin;
    }
}
