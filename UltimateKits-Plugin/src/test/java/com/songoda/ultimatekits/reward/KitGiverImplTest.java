package com.songoda.ultimatekits.reward;

import com.songoda.ultimatekits.api.cooldown.CooldownManager;
import com.songoda.ultimatekits.api.event.KitGivenEvent;
import com.songoda.ultimatekits.api.event.KitPreGiveEvent;
import com.songoda.ultimatekits.api.give.GiveRequest;
import com.songoda.ultimatekits.api.give.GiveResult;
import com.songoda.ultimatekits.api.give.GiveSource;
import com.songoda.ultimatekits.api.kit.KitAnimation;
import com.songoda.ultimatekits.api.kit.KitItem;
import com.songoda.ultimatekits.api.kit.RewardOptions;
import com.songoda.ultimatekits.config.GeneralSettingsView;
import com.songoda.ultimatekits.cooldown.CooldownRecorder;
import com.songoda.ultimatekits.economy.Economy;
import com.songoda.ultimatekits.kit.KitDefinition;
import org.bukkit.Material;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.mockito.InOrder;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class KitGiverImplTest {

    private static final UUID PLAYER_ID = UUID.fromString("00000000-0000-0000-0000-0000000000a1");

    private final CooldownManager cooldowns = mock(CooldownManager.class);
    private final CooldownRecorder recorder = mock(CooldownRecorder.class);
    private final Economy economy = mock(Economy.class);
    private final RewardSelector selector = mock(RewardSelector.class);
    private final RewardDeliverer deliverer = mock(RewardDeliverer.class);
    private final RewardPresenter presenter = mock(RewardPresenter.class);
    private final PendingRewards pending = mock(PendingRewards.class);
    private final GeneralSettingsView settings = mock(GeneralSettingsView.class);
    private final PluginManager pluginManager = mock(PluginManager.class);
    private final Player player = mock(Player.class);
    private final PlayerInventory inventory = mock(PlayerInventory.class);

    private final ItemStack occupiedSlot = occupiedSlot();
    private final KitDefinition kit = new KitDefinition("tools");
    private final KitItem reward = Rewards.command("say hi");

    private KitGiverImpl giver;

    @BeforeEach
    void setUp() {
        giver = new KitGiverImpl(cooldowns, recorder, economy, selector, deliverer, presenter, pending,
                settings, pluginManager);

        kit.setItems(List.of(reward));

        when(player.getUniqueId()).thenReturn(PLAYER_ID);
        when(player.getName()).thenReturn("Steve");
        when(player.hasPermission(anyString())).thenReturn(true);
        when(player.getInventory()).thenReturn(inventory);
        when(cooldowns.getRemaining(any(), any())).thenReturn(Optional.empty());
        when(selector.select(any(), any(), anyInt())).thenReturn(List.of(reward));
        when(settings.requireInventorySpace()).thenReturn(true);
    }

    @Test
    void refusesWithoutClaimPermission() {
        when(player.hasPermission("ultimatekits.claim.tools")).thenReturn(false);

        assertThat(giver.give(GiveRequest.claim(player, kit)))
                .isEqualTo(new GiveResult.Refused(GiveResult.Reason.NO_PERMISSION));
        verifyNoInteractions(recorder, deliverer, pending, presenter);
    }

    @Test
    void refusesAPurchaseWithoutTheBuyPermission() {
        kit.setPrice(BigDecimal.TEN);
        when(player.hasPermission("ultimatekits.buy.tools")).thenReturn(false);

        assertThat(giver.give(GiveRequest.purchase(player, kit)))
                .isEqualTo(new GiveResult.Refused(GiveResult.Reason.NO_PERMISSION));
    }

    @Test
    void refusesWhenOnCooldown() {
        kit.setDelaySeconds(600);
        when(cooldowns.getRemaining(PLAYER_ID, kit)).thenReturn(Optional.of(Duration.ofMinutes(5)));

        assertThat(giver.give(GiveRequest.claim(player, kit)))
                .isEqualTo(new GiveResult.Refused(GiveResult.Reason.COOLDOWN));
        verifyNoInteractions(recorder, deliverer);
    }

    @Test
    void refusesSingleUseAlreadyClaimed() {
        kit.setDelaySeconds(-1);
        when(cooldowns.hasClaimed(PLAYER_ID, kit)).thenReturn(true);

        assertThat(giver.give(GiveRequest.claim(player, kit)))
                .isEqualTo(new GiveResult.Refused(GiveResult.Reason.ALREADY_CLAIMED));
        verifyNoInteractions(recorder, deliverer);
    }

    @Test
    void refusesWithoutInventorySpace() {
        KitItem bulky = itemReward(1);
        when(selector.select(any(), any(), anyInt())).thenReturn(List.of(bulky));
        fillInventory();

        assertThat(giver.give(GiveRequest.claim(player, kit)))
                .isEqualTo(new GiveResult.Refused(GiveResult.Reason.NO_SPACE));
        verifyNoInteractions(recorder, deliverer);
        verify(pluginManager, never()).callEvent(any(KitPreGiveEvent.class));
    }

    @Test
    void refusesPurchaseWithoutEconomy() {
        kit.setPrice(BigDecimal.TEN);
        when(economy.isAvailable()).thenReturn(false);

        assertThat(giver.give(GiveRequest.purchase(player, kit)))
                .isEqualTo(new GiveResult.Refused(GiveResult.Reason.NO_ECONOMY));
    }

    @Test
    void refusesPurchaseWithInsufficientFunds() {
        kit.setPrice(BigDecimal.TEN);
        when(economy.isAvailable()).thenReturn(true);
        when(economy.balance(player)).thenReturn(BigDecimal.valueOf(9));

        assertThat(giver.give(GiveRequest.purchase(player, kit)))
                .isEqualTo(new GiveResult.Refused(GiveResult.Reason.INSUFFICIENT_FUNDS));
        verify(economy, never()).withdraw(any(), any());
    }

    @Test
    void refusesPurchaseOfAKitThatIsNotForSale() {
        assertThat(giver.give(GiveRequest.purchase(player, kit)))
                .isEqualTo(new GiveResult.Refused(GiveResult.Reason.NOT_FOR_SALE));
        verifyNoInteractions(economy);
    }

    @Test
    void cancelledPreGiveEventGivesNothingAndRecordsNoCooldown() {
        kit.setPrice(BigDecimal.TEN);
        when(economy.isAvailable()).thenReturn(true);
        when(economy.balance(player)).thenReturn(BigDecimal.valueOf(100));
        cancelPreGiveEvent();

        assertThat(giver.give(GiveRequest.purchase(player, kit)))
                .isEqualTo(new GiveResult.Refused(GiveResult.Reason.CANCELLED));
        verifyNoInteractions(recorder, deliverer, pending, presenter);
        verify(economy, never()).withdraw(any(), any());
        verify(pluginManager, never()).callEvent(any(KitGivenEvent.class));
    }

    @Test
    void recordsCooldownOnlyAfterChecksPass() {
        kit.setDelaySeconds(60);

        GiveResult result = giver.give(GiveRequest.claim(player, kit));

        assertThat(result).isEqualTo(new GiveResult.Given(List.of(reward)));

        InOrder order = inOrder(pluginManager, recorder, deliverer);
        order.verify(pluginManager).callEvent(any(KitPreGiveEvent.class));
        order.verify(recorder).record(eq(PLAYER_ID), eq(kit), any(Instant.class));
        order.verify(deliverer).deliver(player, "tools", List.of(reward));
        order.verify(pluginManager).callEvent(any(KitGivenEvent.class));
    }

    @Test
    void aKitWithoutADelayRecordsNoCooldown() {
        giver.give(GiveRequest.claim(player, kit));

        verify(recorder, never()).record(any(), any(), any());
    }

    @Test
    void aSingleUseKitIsRecordedEvenThoughItHasNoDelay() {
        kit.setDelaySeconds(-1);

        giver.give(GiveRequest.claim(player, kit));

        verify(recorder).record(eq(PLAYER_ID), eq(kit), any(Instant.class));
    }

    @Test
    void withdrawsBeforeDeliveringAndRefundsWhenDeliveryFails() {
        kit.setDelaySeconds(60);
        kit.setPrice(BigDecimal.TEN);
        when(economy.isAvailable()).thenReturn(true);
        when(economy.balance(player)).thenReturn(BigDecimal.valueOf(100));
        when(economy.withdraw(player, BigDecimal.TEN)).thenReturn(true);
        RuntimeException failure = new IllegalStateException("delivery blew up");
        doThrow(failure).when(deliverer).deliver(any(), any(), any());

        assertThatThrownBy(() -> giver.give(GiveRequest.purchase(player, kit))).isSameAs(failure);

        InOrder order = inOrder(economy, recorder, deliverer);
        order.verify(economy).withdraw(player, BigDecimal.TEN);
        order.verify(recorder).record(eq(PLAYER_ID), eq(kit), any(Instant.class));
        order.verify(deliverer).deliver(player, "tools", List.of(reward));
        order.verify(economy).deposit(player, BigDecimal.TEN);
        verify(pluginManager, never()).callEvent(any(KitGivenEvent.class));
    }

    @Test
    void refusesWhenTheWithdrawalItselfFails() {
        kit.setPrice(BigDecimal.TEN);
        when(economy.isAvailable()).thenReturn(true);
        when(economy.balance(player)).thenReturn(BigDecimal.valueOf(100));
        when(economy.withdraw(player, BigDecimal.TEN)).thenReturn(false);

        assertThat(giver.give(GiveRequest.purchase(player, kit)))
                .isEqualTo(new GiveResult.Refused(GiveResult.Reason.INSUFFICIENT_FUNDS));
        verifyNoInteractions(recorder, deliverer);
    }

    @Test
    void refusesWithNoEconomyWhenTheEconomyDisappearsBeforeTheWithdrawal() {
        kit.setPrice(BigDecimal.TEN);
        when(economy.isAvailable()).thenReturn(true, false);
        when(economy.balance(player)).thenReturn(BigDecimal.valueOf(100));
        when(economy.withdraw(player, BigDecimal.TEN)).thenReturn(false);

        assertThat(giver.give(GiveRequest.purchase(player, kit)))
                .isEqualTo(new GiveResult.Refused(GiveResult.Reason.NO_ECONOMY));
        verifyNoInteractions(recorder, deliverer);
    }

    @Test
    void rouletteRegistersPendingRewardBeforePresenting() {
        kit.setAnimation(KitAnimation.ROULETTE);
        when(selector.spin(kit)).thenReturn(reward);
        PendingReward owed = new PendingReward(UUID.randomUUID(), PLAYER_ID, "tools", GiveSource.KEY, List.of(reward));
        when(pending.add(PLAYER_ID, kit, GiveSource.KEY, List.of(reward))).thenReturn(owed);

        GiveResult result = giver.give(new GiveRequest(player, kit, GiveSource.KEY, OptionalInt.empty(),
                1, false, false, false));

        assertThat(result).isEqualTo(new GiveResult.Given(List.of(reward)));

        InOrder order = inOrder(pending, presenter);
        order.verify(pending).add(PLAYER_ID, kit, GiveSource.KEY, List.of(reward));
        ArgumentCaptor<Runnable> deliver = ArgumentCaptor.forClass(Runnable.class);
        order.verify(presenter).present(eq(player), eq(kit), eq(List.of(reward)), deliver.capture());
        verify(deliverer, never()).deliver(any(), any(), any());

        runResolvingPlayer(deliver.getValue(), player);
        verify(pending).deliver(player, owed.id());
    }

    @Test
    void anAnimationThatEndsAfterThePlayerLeftKeepsTheRewardOwed() {
        kit.setAnimation(KitAnimation.ROULETTE);
        when(selector.spin(kit)).thenReturn(reward);
        PendingReward owed = new PendingReward(UUID.randomUUID(), PLAYER_ID, "tools", GiveSource.KEY, List.of(reward));
        when(pending.add(any(), any(), any(), any())).thenReturn(owed);

        giver.give(new GiveRequest(player, kit, GiveSource.KEY, OptionalInt.empty(), 1, false, false, false));

        ArgumentCaptor<Runnable> deliver = ArgumentCaptor.forClass(Runnable.class);
        verify(presenter).present(any(), any(), any(), deliver.capture());
        runResolvingPlayer(deliver.getValue(), null);

        verify(pending, never()).deliver(any(), any());
    }

    /**
     * The give pipeline resolves the recipient when the animation ends, so the test has to answer
     * that lookup rather than hand the runnable a player.
     */
    private void runResolvingPlayer(Runnable delivery, Player resolved) {
        try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
            bukkit.when(() -> Bukkit.getPlayer(PLAYER_ID)).thenReturn(resolved);
            delivery.run();
        }
    }

    @Test
    void rouletteOnlyNeedsASingleFreeSlot() {
        kit.setAnimation(KitAnimation.ROULETTE);
        KitItem bulky = itemReward(64);
        when(selector.spin(kit)).thenReturn(bulky);
        when(pending.add(any(), any(), any(), any()))
                .thenReturn(new PendingReward(UUID.randomUUID(), PLAYER_ID, "tools", GiveSource.CLAIM, List.of(reward)));
        when(inventory.getItem(anyInt())).thenReturn(occupiedSlot);
        when(inventory.getItem(0)).thenReturn(null);

        assertThat(giver.give(GiveRequest.claim(player, kit))).isInstanceOf(GiveResult.Given.class);
    }

    @Test
    void rouletteNeedsOneFreeSlotPerSpinOfTheMultiplier() {
        kit.setAnimation(KitAnimation.ROULETTE);
        KitItem bulky = itemReward(1);
        when(selector.spin(kit)).thenReturn(bulky);
        when(inventory.getItem(anyInt())).thenReturn(occupiedSlot);
        when(inventory.getItem(0)).thenReturn(null);

        GiveRequest twoSpins = GiveRequest.claim(player, kit).withMultiplier(2);

        assertThat(giver.give(twoSpins)).isEqualTo(new GiveResult.Refused(GiveResult.Reason.NO_SPACE));

        when(inventory.getItem(1)).thenReturn(null);
        when(pending.add(any(), any(), any(), any())).thenReturn(pendingReward());

        assertThat(giver.give(twoSpins)).isInstanceOf(GiveResult.Given.class);
    }

    @Test
    void aFailingRoulettePresenterKeepsTheRewardOwedAndRefundsNothing() {
        kit.setAnimation(KitAnimation.ROULETTE);
        kit.setPrice(BigDecimal.TEN);
        when(selector.spin(kit)).thenReturn(reward);
        when(economy.isAvailable()).thenReturn(true);
        when(economy.balance(player)).thenReturn(BigDecimal.valueOf(100));
        when(economy.withdraw(player, BigDecimal.TEN)).thenReturn(true);
        PendingReward owed = pendingReward();
        when(pending.add(PLAYER_ID, kit, GiveSource.PURCHASE, List.of(reward))).thenReturn(owed);
        doThrow(new IllegalStateException("gui blew up"))
                .when(presenter).present(any(), any(), any(), any());

        GiveResult result = giver.give(GiveRequest.purchase(player, kit));

        assertThat(result).isEqualTo(new GiveResult.Given(List.of(reward)));
        verify(pending).add(PLAYER_ID, kit, GiveSource.PURCHASE, List.of(reward));
        verify(economy, never()).deposit(any(), any());
        verify(pluginManager).callEvent(any(KitGivenEvent.class));
    }

    @Test
    void aFailingPendingRegistrationForAPurchaseRefundsAndRethrows() {
        kit.setAnimation(KitAnimation.ROULETTE);
        kit.setPrice(BigDecimal.TEN);
        when(selector.spin(kit)).thenReturn(reward);
        when(economy.isAvailable()).thenReturn(true);
        when(economy.balance(player)).thenReturn(BigDecimal.valueOf(100));
        when(economy.withdraw(player, BigDecimal.TEN)).thenReturn(true);
        RuntimeException failure = new IllegalStateException("database down");
        when(pending.add(any(), any(), any(), any())).thenThrow(failure);

        assertThatThrownBy(() -> giver.give(GiveRequest.purchase(player, kit))).isSameAs(failure);

        verify(economy).deposit(player, BigDecimal.TEN);
        verifyNoInteractions(presenter);
    }

    @Test
    void forcedRequestBypassesPermissionAndCooldown() {
        when(player.hasPermission(anyString())).thenReturn(false);
        when(cooldowns.getRemaining(PLAYER_ID, kit)).thenReturn(Optional.of(Duration.ofMinutes(5)));
        when(cooldowns.hasClaimed(PLAYER_ID, kit)).thenReturn(true);

        assertThat(giver.give(GiveRequest.forced(player, kit, GiveSource.COMMAND)))
                .isEqualTo(new GiveResult.Given(List.of(reward)));
        verify(deliverer).deliver(player, "tools", List.of(reward));
    }

    @ParameterizedTest
    @EnumSource(value = GiveSource.class, names = {"KEY", "CRATE", "COMMAND", "STARTER"})
    void aGiveThatIgnoresTheCooldownDoesNotStartOne(GiveSource source) {
        kit.setDelaySeconds(60);

        assertThat(giver.give(GiveRequest.forced(player, kit, source))).isInstanceOf(GiveResult.Given.class);

        verify(deliverer).deliver(player, "tools", List.of(reward));
        verifyNoInteractions(recorder);
    }

    @Test
    void ignoreInventorySpaceSkipsSpaceCheck() {
        KitItem bulky = itemReward(1);
        when(selector.select(any(), any(), anyInt())).thenReturn(List.of(bulky));
        fillInventory();

        GiveResult result = giver.give(GiveRequest.claim(player, kit).withIgnoreInventorySpace());

        assertThat(result).isInstanceOf(GiveResult.Given.class);
        verify(inventory, never()).getItem(anyInt());
    }

    /**
     * A roulette kit with nothing in it used to record a cooldown and write a pending row for a
     * reward that did not exist, leaving the player with nothing and a wait.
     */
    @Test
    void anEmptyRouletteKitIsRefusedBeforeAnythingIsRecorded() {
        kit.setAnimation(KitAnimation.ROULETTE);
        kit.setDelaySeconds(600);
        kit.setItems(List.of());

        assertThat(giver.give(GiveRequest.claim(player, kit)))
                .isEqualTo(new GiveResult.Refused(GiveResult.Reason.NO_REWARDS));
        verify(selector, never()).spin(any());
        verifyNoInteractions(recorder, pending, presenter, deliverer);
    }

    @Test
    void anEmptyKitIsRefusedEvenWhenTheGiveIsForced() {
        kit.setItems(List.of());

        assertThat(giver.give(GiveRequest.forced(player, kit, GiveSource.COMMAND)))
                .isEqualTo(new GiveResult.Refused(GiveResult.Reason.NO_REWARDS));
        verifyNoInteractions(recorder, deliverer);
    }

    /**
     * The cache is empty until the player's rows arrive, so answering from it would hand out a kit
     * that is really on cooldown - repeatable at will by relogging.
     */
    @Test
    void refusesWhileTheClaimsAreStillBeingRead() {
        kit.setDelaySeconds(600);
        when(cooldowns.isLoading(PLAYER_ID)).thenReturn(true);

        assertThat(giver.give(GiveRequest.claim(player, kit)))
                .isEqualTo(new GiveResult.Refused(GiveResult.Reason.NOT_READY));
        verifyNoInteractions(recorder, deliverer, pending, presenter);
    }

    @Test
    void aSingleUseKitIsAlsoRefusedWhileTheClaimsAreStillBeingRead() {
        kit.setDelaySeconds(-1);
        when(cooldowns.isLoading(PLAYER_ID)).thenReturn(true);

        assertThat(giver.give(GiveRequest.claim(player, kit)))
                .isEqualTo(new GiveResult.Refused(GiveResult.Reason.NOT_READY));
        verifyNoInteractions(recorder, deliverer);
    }

    /**
     * A key or a crate ignores the cooldown altogether, so it has nothing to wait for.
     */
    @Test
    void aRequestThatIgnoresTheCooldownIsGivenWhileTheClaimsAreStillBeingRead() {
        kit.setDelaySeconds(600);
        when(cooldowns.isLoading(PLAYER_ID)).thenReturn(true);

        assertThat(giver.give(GiveRequest.forced(player, kit, GiveSource.KEY)))
                .isInstanceOf(GiveResult.Given.class);
    }

    @Test
    void aKitWithNoDelayIsGivenWhileTheClaimsAreStillBeingRead() {
        when(cooldowns.isLoading(PLAYER_ID)).thenReturn(true);

        assertThat(giver.give(GiveRequest.claim(player, kit))).isInstanceOf(GiveResult.Given.class);
    }

    private void cancelPreGiveEvent() {
        doAnswer(invocation -> {
            ((KitPreGiveEvent) invocation.getArgument(0)).setCancelled(true);
            return null;
        }).when(pluginManager).callEvent(any(KitPreGiveEvent.class));
    }

    private void fillInventory() {
        when(inventory.getItem(anyInt())).thenReturn(occupiedSlot);
    }

    private PendingReward pendingReward() {
        return new PendingReward(UUID.randomUUID(), PLAYER_ID, kit.key(), GiveSource.CLAIM, List.of(reward));
    }

    private static ItemStack occupiedSlot() {
        ItemStack stack = mock(ItemStack.class);
        when(stack.getType()).thenReturn(Material.STONE);
        return stack;
    }

    private static KitItem itemReward(int amount) {
        ItemStack stack = mock(ItemStack.class);
        when(stack.getAmount()).thenReturn(amount);
        when(stack.getMaxStackSize()).thenReturn(64);
        return new KitItem.ItemReward(stack, RewardOptions.defaults());
    }
}
