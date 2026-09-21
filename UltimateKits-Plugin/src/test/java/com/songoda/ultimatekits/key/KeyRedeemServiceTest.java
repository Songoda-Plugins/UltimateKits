package com.songoda.ultimatekits.key;

import com.songoda.ultimatekits.api.give.GiveRequest;
import com.songoda.ultimatekits.api.give.GiveResult;
import com.songoda.ultimatekits.api.give.GiveSource;
import com.songoda.ultimatekits.api.give.KitGiver;
import com.songoda.ultimatekits.api.cooldown.CooldownManager;
import com.songoda.ultimatekits.api.key.KeyDefinition;
import com.songoda.ultimatekits.api.kit.KitItem;
import com.songoda.ultimatekits.api.kit.RewardOptions;
import com.songoda.ultimatekits.config.GeneralSettingsView;
import com.songoda.ultimatekits.cooldown.CooldownRecorder;
import com.songoda.ultimatekits.economy.Economy;
import com.songoda.ultimatekits.gui.FakeTexts;
import com.songoda.ultimatekits.gui.LegacyItemText;
import com.songoda.ultimatekits.kit.KitDefinition;
import com.songoda.ultimatekits.reward.KitGiverImpl;
import com.songoda.ultimatekits.reward.PendingRewards;
import com.songoda.ultimatekits.reward.RewardDeliverer;
import com.songoda.ultimatekits.reward.RewardPresenter;
import com.songoda.ultimatekits.reward.RewardSelector;
import org.bukkit.Material;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class KeyRedeemServiceTest {

    private static final GiveResult GIVEN = new GiveResult.Given(List.of());
    private static final GiveResult REFUSED = new GiveResult.Refused(GiveResult.Reason.NO_SPACE);

    private final KitGiver giver = mock(KitGiver.class);
    private final GeneralSettingsView settings = mock(GeneralSettingsView.class);
    private final KeysConfig definitions = new KeysConfig();
    private final KitDefinition tools = kitWithAReward();

    private ServerMock server;
    private PlayerMock player;
    private KeyItems keys;
    private KeyRedeemService service;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        Plugin plugin = MockBukkit.createMockPlugin();
        player = server.addPlayer();
        when(settings.keyMaterial()).thenReturn(Material.TRIPWIRE_HOOK);
        keys = new KeyItems(plugin, settings, new FakeTexts(), new LegacyItemText());
        service = new KeyRedeemService(keys, definitions, giver);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void exactlyOneKeyIsConsumedOnSuccess() {
        hold(key("tools", "Regular", 3));
        when(giver.give(any())).thenReturn(GIVEN);

        KeyRedeemService.Result result = service.redeem(player, tools, EquipmentSlot.HAND);

        assertThat(result.outcome()).isEqualTo(KeyRedeemService.Outcome.REDEEMED);
        assertThat(held().getAmount()).isEqualTo(2);
        assertThat(keys.read(held())).contains(new KeyTag(Optional.of("tools"), "Regular"));
    }

    @Test
    void theLastKeyLeavesAnEmptyHand() {
        hold(key("tools", "Regular", 1));
        when(giver.give(any())).thenReturn(GIVEN);

        assertThat(service.redeem(player, tools, EquipmentSlot.HAND).outcome())
                .isEqualTo(KeyRedeemService.Outcome.REDEEMED);
        assertThat(held()).matches(item -> item == null || item.getType() == Material.AIR);
    }

    @Test
    void keyIsNotConsumedWhenGiveIsRefused() {
        hold(key("tools", "Regular", 3));
        when(giver.give(any())).thenReturn(REFUSED);

        KeyRedeemService.Result result = service.redeem(player, tools, EquipmentSlot.HAND);

        assertThat(result.outcome()).isEqualTo(KeyRedeemService.Outcome.REFUSED);
        assertThat(result.give()).contains(REFUSED);
        assertThat(held().getAmount()).isEqualTo(3);
    }

    /**
     * Design 6.2 in one assertion: the pipeline has to have decided before anything is taken, so
     * the key is still whole while {@code give} runs.
     */
    @Test
    void theKeyIsStillInTheHandWhileTheGivePipelineRuns() {
        hold(key("tools", "Regular", 3));
        AtomicInteger seenByTheGiver = new AtomicInteger();
        when(giver.give(any())).thenAnswer(invocation -> {
            seenByTheGiver.set(held().getAmount());
            return GIVEN;
        });

        service.redeem(player, tools, EquipmentSlot.HAND);

        assertThat(seenByTheGiver).hasValue(3);
        assertThat(held().getAmount()).isEqualTo(2);
    }

    @Test
    void keyForAnotherKitIsRejectedAndKept() {
        hold(key("bettertools", "Regular", 3));

        KeyRedeemService.Result result = service.redeem(player, tools, EquipmentSlot.HAND);

        assertThat(result.outcome()).isEqualTo(KeyRedeemService.Outcome.WRONG_KIT);
        assertThat(held().getAmount()).isEqualTo(3);
        verifyNoInteractions(giver);
    }

    @Test
    void anyKeyOpensAnyKit() {
        hold(anyKey("Ultra", 2));
        when(giver.give(any())).thenReturn(GIVEN);

        assertThat(service.redeem(player, tools, EquipmentSlot.HAND).outcome())
                .isEqualTo(KeyRedeemService.Outcome.REDEEMED);
        assertThat(service.redeem(player, new KitDefinition("bettertools"), EquipmentSlot.HAND).outcome())
                .isEqualTo(KeyRedeemService.Outcome.REDEEMED);
        assertThat(held()).matches(item -> item == null || item.getType() == Material.AIR);
    }

    @Test
    void nonKeyItemIsRejected() {
        hold(new ItemStack(Material.TRIPWIRE_HOOK, 3));

        KeyRedeemService.Result result = service.redeem(player, tools, EquipmentSlot.HAND);

        assertThat(result.outcome()).isEqualTo(KeyRedeemService.Outcome.NOT_A_KEY);
        assertThat(held().getAmount()).isEqualTo(3);
        verifyNoInteractions(giver);
    }

    @Test
    void anEmptyHandIsRejected() {
        assertThat(service.redeem(player, tools, EquipmentSlot.HAND).outcome())
                .isEqualTo(KeyRedeemService.Outcome.NOT_A_KEY);
        verifyNoInteractions(giver);
    }

    /**
     * A key type deleted from keys.yml has no item count and no multiplier to give, so the key is
     * left with the player rather than swallowed for an unknown reward.
     */
    @Test
    void aKeyWhoseTypeIsGoneIsKept() {
        hold(keys.create(Optional.of(tools), KeyDefinitionEntry.of("Retired", 1, 1, false), 2));

        assertThat(service.redeem(player, tools, EquipmentSlot.HAND).outcome())
                .isEqualTo(KeyRedeemService.Outcome.UNKNOWN_TYPE);
        assertThat(held().getAmount()).isEqualTo(2);
        verifyNoInteractions(giver);
    }

    @Test
    void theRequestCarriesTheDefinitionsLimitAndMultiplierAndIgnoresTheCooldown() {
        hold(key("tools", "Regular", 1));
        when(giver.give(any())).thenReturn(GIVEN);

        service.redeem(player, tools, EquipmentSlot.HAND);

        assertThat(request()).satisfies(request -> {
            assertThat(request.source()).isEqualTo(GiveSource.KEY);
            assertThat(request.kit()).isEqualTo(tools);
            assertThat(request.itemLimit()).isEqualTo(OptionalInt.of(3));
            assertThat(request.multiplier()).isEqualTo(1);
            assertThat(request.ignoreCooldown()).isTrue();
            assertThat(request.ignorePermission()).isTrue();
            assertThat(request.ignoreInventorySpace()).isFalse();
        });
    }

    /**
     * The Insane key gives the kit twice; on a roulette kit that is two spins (task 5).
     */
    @Test
    void aMultiplyingKeyAsksForAllItemsTwice() {
        hold(key("tools", "Insane", 1));
        when(giver.give(any())).thenReturn(GIVEN);

        service.redeem(player, tools, EquipmentSlot.HAND);

        assertThat(request().itemLimit()).isEqualTo(OptionalInt.empty());
        assertThat(request().multiplier()).isEqualTo(2);
    }

    /**
     * Design 6.2's "cannot happen" branch: if something emptied the slot between the decision and
     * the consumption, the reward is already owed and no other item is taken in its place.
     */
    @Test
    void aSlotEmptiedByTheGiveIsReportedAndNothingElseIsTaken() {
        hold(key("tools", "Regular", 3));
        when(giver.give(any())).thenAnswer(invocation -> {
            player.getInventory().setItem(EquipmentSlot.HAND, new ItemStack(Material.DIAMOND, 5));
            return GIVEN;
        });

        assertThat(service.redeem(player, tools, EquipmentSlot.HAND).outcome())
                .isEqualTo(KeyRedeemService.Outcome.SLOT_CHANGED);
        assertThat(held()).isEqualTo(new ItemStack(Material.DIAMOND, 5));
    }

    @Test
    void theOffHandIsItsOwnSlot() {
        player.getInventory().setItem(EquipmentSlot.OFF_HAND, key("tools", "Regular", 2));
        when(giver.give(any())).thenReturn(GIVEN);

        assertThat(service.redeem(player, tools, EquipmentSlot.HAND).outcome())
                .isEqualTo(KeyRedeemService.Outcome.NOT_A_KEY);
        assertThat(service.redeem(player, tools, EquipmentSlot.OFF_HAND).outcome())
                .isEqualTo(KeyRedeemService.Outcome.REDEEMED);
        assertThat(player.getInventory().getItem(EquipmentSlot.OFF_HAND).getAmount()).isEqualTo(1);
    }

    /**
     * Deliberate, and pinned here so it is not "fixed" by accident. When delivery throws part-way
     * through a reward list, {@code KitGiverImpl} refunds and rethrows, the exception leaves
     * {@code give} before the consumption step, and the key stays with the player along with
     * whatever was already delivered. A server fault the player cannot trigger should not cost him
     * a paid-for key; charging one for a partial reward is the worse of the two failures.
     */
    @Test
    void aDeliveryThatThrowsPartWayThroughDeliberatelyLeavesTheKeyWithThePlayer() {
        hold(key("tools", "Regular", 3));
        RewardDeliverer deliverer = mock(RewardDeliverer.class);
        doThrow(new IllegalStateException("two of three rewards delivered, then the world unloaded"))
                .when(deliverer).deliver(any(), anyString(), anyList());
        KeyRedeemService service = new KeyRedeemService(keys, definitions, giverDelivering(deliverer));

        assertThatThrownBy(() -> service.redeem(player, tools, EquipmentSlot.HAND))
                .isInstanceOf(IllegalStateException.class);

        assertThat(held().getAmount()).isEqualTo(3);
    }

    private static KitDefinition kitWithAReward() {
        KitDefinition kit = new KitDefinition("tools");
        kit.setItems(List.of(new KitItem.CommandReward("say hi", RewardOptions.defaults())));
        return kit;
    }

    private KitGiverImpl giverDelivering(RewardDeliverer deliverer) {
        CooldownManager cooldowns = mock(CooldownManager.class);
        when(cooldowns.getRemaining(any(), any())).thenReturn(Optional.empty());
        RewardSelector selector = mock(RewardSelector.class);
        when(selector.select(any(), any(), anyInt()))
                .thenReturn(List.of(new KitItem.CommandReward("say hi", RewardOptions.defaults())));
        return new KitGiverImpl(cooldowns, mock(CooldownRecorder.class), mock(Economy.class), selector,
                deliverer, mock(RewardPresenter.class), mock(PendingRewards.class),
                mock(GeneralSettingsView.class), mock(PluginManager.class));
    }

    private GiveRequest request() {
        ArgumentCaptor<GiveRequest> captor = ArgumentCaptor.forClass(GiveRequest.class);
        verify(giver).give(captor.capture());
        return captor.getValue();
    }

    private void hold(ItemStack item) {
        player.getInventory().setItem(EquipmentSlot.HAND, item);
    }

    private ItemStack held() {
        return player.getInventory().getItem(EquipmentSlot.HAND);
    }

    private ItemStack key(String kitKey, String definitionName, int amount) {
        return keys.create(Optional.of(new KitDefinition(kitKey)), definition(definitionName), amount);
    }

    private ItemStack anyKey(String definitionName, int amount) {
        return keys.create(Optional.empty(), definition(definitionName), amount);
    }

    private KeyDefinition definition(String name) {
        return definitions.get(name).orElseThrow();
    }
}
