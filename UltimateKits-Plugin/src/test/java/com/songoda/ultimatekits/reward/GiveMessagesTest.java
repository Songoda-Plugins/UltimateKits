package com.songoda.ultimatekits.reward;

import com.songoda.core.vortexcore.text.MiniMessagePlaceholder;
import com.songoda.core.vortexcore.text.lang.Lang;
import com.songoda.ultimatekits.api.cooldown.CooldownManager;
import com.songoda.ultimatekits.api.give.GiveResult;
import com.songoda.ultimatekits.api.give.GiveSource;
import com.songoda.ultimatekits.api.kit.KitAnimation;
import com.songoda.ultimatekits.config.GeneralSettingsView;
import com.songoda.ultimatekits.kit.KitDefinition;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

import java.time.Duration;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class GiveMessagesTest {

    private static final UUID PLAYER_ID = UUID.fromString("00000000-0000-0000-0000-0000000000b2");

    private final CooldownManager cooldowns = mock(CooldownManager.class);
    private final GeneralSettingsView settings = mock(GeneralSettingsView.class);
    private final GiveMessages messages = new GiveMessages(cooldowns, settings);
    private final KitDefinition kit = new KitDefinition("better_tools");
    private final Player player = mock(Player.class);

    private MockedStatic<Lang> lang;

    @BeforeEach
    void setUp() {
        lang = mockStatic(Lang.class);
        lang.when(() -> Lang.getString(anyString(), anyString()))
                .thenAnswer(invocation -> invocation.getArgument(1));
        when(player.getUniqueId()).thenReturn(PLAYER_ID);
        when(settings.playClaimSound()).thenReturn(true);
    }

    @AfterEach
    void tearDown() {
        lang.close();
    }

    @Test
    void eachSourceHasItsOwnSuccessMessage() {
        GiveSource[] sources = GiveSource.values();
        for (GiveSource source : sources) {
            messages.send(player, kit, source, new GiveResult.Given(List.of()));
        }

        assertThat(keysBySource(sources)).containsExactlyInAnyOrderEntriesOf(Map.of(
                GiveSource.CLAIM, "General.Kit Received",
                GiveSource.COMMAND, "General.Kit Received",
                GiveSource.STARTER, "General.Kit Received",
                GiveSource.PURCHASE, "General.Kit Purchased",
                GiveSource.KEY, "General.Key Redeemed",
                GiveSource.CRATE, "General.Crate Opened"));
    }

    @Test
    void everyRefusalReasonSendsItsOwnGeneralKey() {
        GiveResult.Reason[] reasons = GiveResult.Reason.values();
        for (GiveResult.Reason reason : reasons) {
            messages.send(player, kit, GiveSource.CLAIM, new GiveResult.Refused(reason));
        }

        assertThat(sentKeys(reasons.length))
                .allSatisfy(key -> assertThat(key).startsWith("General.")
                        .hasSizeGreaterThan("General.".length()))
                .doesNotHaveDuplicates();
    }

    @Test
    void sendingASuccessPassesOnlyTheKitName() {
        messages.send(player, kit, GiveSource.PURCHASE, new GiveResult.Given(List.of()));

        assertThat(placeholderValues("General.Kit Purchased")).containsExactly("Better Tools");
    }

    @Test
    void sendingACooldownRefusalAddsTheRemainingTime() {
        when(cooldowns.getRemaining(PLAYER_ID, kit)).thenReturn(Optional.of(Duration.ofSeconds(3720)));

        messages.send(player, kit, GiveSource.CLAIM, new GiveResult.Refused(GiveResult.Reason.COOLDOWN));

        assertThat(placeholderValues("General.Cooldown")).containsExactly("Better Tools", "1h 2m");
    }

    @Test
    void aCooldownThatAlreadyExpiredStillSendsATimePlaceholder() {
        when(cooldowns.getRemaining(PLAYER_ID, kit)).thenReturn(Optional.empty());

        messages.send(player, kit, GiveSource.CLAIM, new GiveResult.Refused(GiveResult.Reason.COOLDOWN));

        assertThat(placeholderValues("General.Cooldown")).hasSize(2);
    }

    @Test
    void otherRefusalsDoNotConsultTheCooldownManager() {
        messages.send(player, kit, GiveSource.CLAIM, new GiveResult.Refused(GiveResult.Reason.NO_SPACE));

        assertThat(placeholderValues("General.Inventory Full")).containsExactly("Better Tools");
        verifyNoInteractions(cooldowns);
    }

    @Test
    void aSuccessfulGivePlaysTheClaimSound() {
        messages.send(player, kit, GiveSource.CLAIM, new GiveResult.Given(List.of()));

        verify(player).playSound(player, Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.0f);
    }

    @Test
    void theSettingSilencesTheClaimSound() {
        when(settings.playClaimSound()).thenReturn(false);

        messages.send(player, kit, GiveSource.CLAIM, new GiveResult.Given(List.of()));

        verify(player, never()).playSound(any(Player.class), any(Sound.class), anyFloat(), anyFloat());
    }

    @Test
    void aRefusalIsSilent() {
        messages.send(player, kit, GiveSource.CLAIM, new GiveResult.Refused(GiveResult.Reason.NO_SPACE));

        verify(player, never()).playSound(any(Player.class), any(Sound.class), anyFloat(), anyFloat());
    }

    /**
     * The spin plays the same sound when it lands, which is the moment the player really gets
     * anything; playing it here as well would sound it twice for one kit.
     */
    @Test
    void aRouletteKitIsSilentHere() {
        kit.setAnimation(KitAnimation.ROULETTE);

        messages.send(player, kit, GiveSource.CLAIM, new GiveResult.Given(List.of()));

        verify(player, never()).playSound(any(Player.class), any(Sound.class), anyFloat(), anyFloat());
    }

    private Map<GiveSource, String> keysBySource(GiveSource[] sources) {
        List<String> keys = sentKeys(sources.length);
        Map<GiveSource, String> bySource = new LinkedHashMap<>();
        for (int i = 0; i < sources.length; i++) {
            bySource.put(sources[i], keys.get(i));
        }
        return bySource;
    }

    private List<String> sentKeys(int sends) {
        ArgumentCaptor<String> key = ArgumentCaptor.forClass(String.class);
        lang.verify(() -> Lang.send(eq(player), key.capture(), any(MiniMessagePlaceholder[].class)),
                times(sends));
        return key.getAllValues();
    }

    private List<String> placeholderValues(String expectedKey) {
        ArgumentCaptor<MiniMessagePlaceholder[]> captor = ArgumentCaptor.forClass(MiniMessagePlaceholder[].class);
        lang.verify(() -> Lang.send(eq(player), eq(expectedKey), captor.capture()));
        return Arrays.stream(captor.getValue()).map(placeholder -> String.valueOf(placeholder.getValue())).toList();
    }
}
