package com.songoda.ultimatekits.gui;

import com.songoda.core.text.MiniMessagePlaceholder;
import com.songoda.core.text.lang.Lang;
import com.songoda.ultimatekits.Permissions;
import com.songoda.ultimatekits.api.cooldown.CooldownManager;
import com.songoda.ultimatekits.api.give.GiveRequest;
import com.songoda.ultimatekits.api.give.GiveResult;
import com.songoda.ultimatekits.api.give.GiveSource;
import com.songoda.ultimatekits.api.give.KitGiver;
import com.songoda.ultimatekits.block.KitBlockManagerImpl;
import com.songoda.ultimatekits.config.InterfaceSettingsView;
import com.songoda.ultimatekits.config.Settings;
import com.songoda.ultimatekits.economy.Economy;
import com.songoda.ultimatekits.gui.admin.CategoryEditor;
import com.songoda.ultimatekits.gui.admin.KitEditor;
import com.songoda.ultimatekits.kit.KitDefinition;
import com.songoda.ultimatekits.kit.KitManagerImpl;
import com.songoda.ultimatekits.reward.GiveMessages;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

import java.math.BigDecimal;
import java.util.List;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * The routing the menus own: who may preview a kit, and whether a click claims it or buys it.
 * The menus themselves cannot be drawn here - the core's {@code Gui} needs the Adventure bridge,
 * which refuses to install outside a server - so every case below is one that decides before a
 * menu is built.
 */
class MenusTest {

    private final KitManagerImpl kits = mock(KitManagerImpl.class);
    private final KitGiver giver = mock(KitGiver.class);
    private final GiveMessages giveMessages = mock(GiveMessages.class);
    private final KitDefinition kit = new KitDefinition("tools");

    private ServerMock server;
    private Plugin plugin;
    private Menus menus;
    private MockedStatic<Lang> lang;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        plugin = MockBukkit.createMockPlugin();
        lang = mockStatic(Lang.class);
        lang.when(() -> Lang.getString(anyString())).thenAnswer(invocation -> invocation.getArgument(0));
        MenuContext context = new MenuContext(plugin,
                new GuiStyle(mock(InterfaceSettingsView.class), new FakeTexts(), new LegacyItemText(), (head, texture) -> { }, new Random()),
                new FakeTexts(), new LegacyItemText());
        menus = new Menus(context, kits, mock(KitBlockManagerImpl.class), giver, giveMessages,
                mock(CooldownManager.class), mock(Economy.class), mock(Settings.class),
                mock(KitEditor.class), mock(CategoryEditor.class));
    }

    @AfterEach
    void tearDown() {
        lang.close();
        MockBukkit.unmock();
    }

    /**
     * The command used to be the only entry point that checked the preview permission; a kit block
     * or a crate reached the preview without one.
     */
    @Test
    void aViewerWithoutThePreviewPermissionIsRefused() {
        PlayerMock viewer = server.addPlayer("Ada");
        when(kits.mayPreview(viewer, kit)).thenReturn(false);

        menus.openPreview(viewer, kit);

        lang.verify(() -> Lang.send(viewer, "Commands.No Permission"));
        lang.verify(() -> Lang.send(eq(viewer), eq("General.Previewing Kit"),
                any(MiniMessagePlaceholder[].class)), never());
    }

    @Test
    void aViewerWithThePreviewPermissionPassesTheGate() {
        PlayerMock viewer = server.addPlayer("Ada");
        when(kits.mayPreview(viewer, kit)).thenReturn(true);

        assertThat(menus.mayPreview(viewer, kit)).isTrue();
    }

    /**
     * A hidden kit keeps out of the listing, not out of reach: an admin who binds one to a block,
     * or a crate that names one, is deliberately handing out that access.
     */
    @Test
    void aHiddenKitStillPreviews() {
        PlayerMock viewer = server.addPlayer("Ada");
        kit.setHidden(true);
        when(kits.mayPreview(viewer, kit)).thenReturn(true);
        when(kits.getVisibleKits(viewer)).thenReturn(List.of());

        assertThat(menus.mayPreview(viewer, kit)).isTrue();
    }

    @Test
    void anAdminPreviewsWhateverTheSettingSays() {
        PlayerMock admin = server.addPlayer("Admin");
        admin.addAttachment(plugin, Permissions.ADMIN, true);
        when(kits.mayPreview(admin, kit)).thenReturn(false);

        assertThat(menus.mayPreview(admin, kit)).isTrue();
    }

    @Test
    void aKitThePlayerMayClaimIsClaimed() {
        PlayerMock player = server.addPlayer("Ada");
        player.addAttachment(plugin, Permissions.claim(kit), true);
        GiveResult given = new GiveResult.Given(List.of());
        when(giver.give(any())).thenReturn(given);

        menus.claimOrBuy(player, kit);

        ArgumentCaptor<GiveRequest> request = ArgumentCaptor.forClass(GiveRequest.class);
        verify(giver).give(request.capture());
        assertThat(request.getValue().source()).isEqualTo(GiveSource.CLAIM);
        verify(giveMessages).send(player, kit, GiveSource.CLAIM, given);
    }

    /**
     * The rule every claim path shares: a kit for sale that the player has no claim permission for
     * is bought, not refused, and nothing is given or recorded on the way.
     */
    @Test
    void aBuyableKitThePlayerCannotClaimGoesThroughTheBuyFlow() {
        PlayerMock player = server.addPlayer("Ada");
        kit.setPrice(BigDecimal.TEN);

        menus.claimOrBuy(player, kit);

        lang.verify(() -> Lang.send(eq(player), eq("General.No Permission"),
                any(MiniMessagePlaceholder[].class)));
        verifyNoInteractions(giver, giveMessages);
    }

    /**
     * A hand-edited {@code Price: 0.0} is not a sale, so the buy flow never starts and the kit is
     * simply claimed.
     */
    @Test
    void aKitPricedAtZeroIsClaimedRatherThanSold() {
        PlayerMock player = server.addPlayer("Ada");
        kit.setPrice(BigDecimal.ZERO);
        when(giver.give(any())).thenReturn(new GiveResult.Given(List.of()));

        assertThat(kit.isBuyable()).isFalse();
        menus.claimOrBuy(player, kit);

        ArgumentCaptor<GiveRequest> request = ArgumentCaptor.forClass(GiveRequest.class);
        verify(giver).give(request.capture());
        assertThat(request.getValue().source()).isEqualTo(GiveSource.CLAIM);
    }

    @Test
    void aBuyLinkIsSentInsteadOfOpeningTheConfirmMenu() {
        PlayerMock player = server.addPlayer("Ada");
        player.addAttachment(plugin, Permissions.buy(kit), true);
        kit.setLink("https://example.invalid/tools");

        menus.claimOrBuy(player, kit);

        lang.verify(() -> Lang.send(eq(player), eq("General.Buy Link"),
                any(MiniMessagePlaceholder[].class)));
        verifyNoInteractions(giver);
    }
}
