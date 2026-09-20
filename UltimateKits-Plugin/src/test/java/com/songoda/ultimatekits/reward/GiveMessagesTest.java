package com.songoda.ultimatekits.reward;

import com.songoda.core.vortexcore.text.MiniMessagePlaceholder;
import com.songoda.core.vortexcore.text.lang.Lang;
import com.songoda.ultimatekits.api.cooldown.CooldownManager;
import com.songoda.ultimatekits.api.give.GiveResult;
import com.songoda.ultimatekits.api.give.GiveSource;
import com.songoda.ultimatekits.kit.KitDefinition;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

class GiveMessagesTest {

    private static final UUID PLAYER_ID = UUID.fromString("00000000-0000-0000-0000-0000000000b2");

    private final CooldownManager cooldowns = mock(CooldownManager.class);
    private final GiveMessages messages = new GiveMessages(cooldowns);
    private final KitDefinition kit = new KitDefinition("better_tools");
    private final Player player = mock(Player.class);

    private MockedStatic<Lang> lang;

    @BeforeEach
    void setUp() {
        lang = mockStatic(Lang.class);
        lang.when(() -> Lang.getString(anyString(), anyString()))
                .thenAnswer(invocation -> invocation.getArgument(1));
        when(player.getUniqueId()).thenReturn(PLAYER_ID);
    }

    @AfterEach
    void tearDown() {
        lang.close();
    }

    @Test
    void everySourceHasASuccessKeyAndTheyGroupAsSpecified() {
        assertThat(GiveMessages.successKey(GiveSource.CLAIM)).isEqualTo("General.Kit Received");
        assertThat(GiveMessages.successKey(GiveSource.COMMAND)).isEqualTo("General.Kit Received");
        assertThat(GiveMessages.successKey(GiveSource.STARTER)).isEqualTo("General.Kit Received");
        assertThat(GiveMessages.successKey(GiveSource.PURCHASE)).isEqualTo("General.Kit Purchased");
        assertThat(GiveMessages.successKey(GiveSource.KEY)).isEqualTo("General.Key Redeemed");
        assertThat(GiveMessages.successKey(GiveSource.CRATE)).isEqualTo("General.Crate Opened");
    }

    @ParameterizedTest
    @EnumSource(GiveSource.class)
    void aGivenResultMapsToTheSuccessKeyOfItsSource(GiveSource source) {
        assertThat(GiveMessages.keyFor(source, new GiveResult.Given(List.of())))
                .isEqualTo(GiveMessages.successKey(source));
    }

    @Test
    void everyRefusalReasonMapsToItsOwnKey() {
        assertThat(GiveResult.Reason.values())
                .extracting(GiveMessages::refusalKey)
                .doesNotHaveDuplicates();
    }

    @ParameterizedTest
    @EnumSource(GiveResult.Reason.class)
    void aRefusedResultMapsToTheKeyOfItsReasonWhateverTheSource(GiveResult.Reason reason) {
        assertThat(GiveMessages.keyFor(GiveSource.PURCHASE, new GiveResult.Refused(reason)))
                .isEqualTo(GiveMessages.refusalKey(reason));
    }

    @ParameterizedTest
    @EnumSource(GiveResult.Reason.class)
    void everyKeyIsANonEmptyGeneralKey(GiveResult.Reason reason) {
        assertThat(GiveMessages.refusalKey(reason)).startsWith("General.")
                .hasSizeGreaterThan("General.".length());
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
        org.mockito.Mockito.verifyNoInteractions(cooldowns);
    }

    private List<String> placeholderValues(String expectedKey) {
        ArgumentCaptor<MiniMessagePlaceholder[]> captor = ArgumentCaptor.forClass(MiniMessagePlaceholder[].class);
        lang.verify(() -> Lang.send(eq(player), eq(expectedKey), captor.capture()));
        return Arrays.stream(captor.getValue()).map(placeholder -> String.valueOf(placeholder.getValue())).toList();
    }
}
