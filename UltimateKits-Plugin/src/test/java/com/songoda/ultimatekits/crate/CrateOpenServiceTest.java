package com.songoda.ultimatekits.crate;

import com.songoda.ultimatekits.api.give.GiveRequest;
import com.songoda.ultimatekits.api.give.GiveResult;
import com.songoda.ultimatekits.api.give.GiveSource;
import com.songoda.ultimatekits.api.give.KitGiver;
import com.songoda.ultimatekits.api.key.CrateDefinition;
import com.songoda.ultimatekits.api.kit.Kit;
import com.songoda.ultimatekits.api.kit.KitManager;
import com.songoda.ultimatekits.gui.FakeTexts;
import com.songoda.ultimatekits.gui.LegacyItemText;
import com.songoda.ultimatekits.kit.KitDefinition;
import org.bukkit.Material;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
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
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class CrateOpenServiceTest {

    private static final GiveResult GIVEN = new GiveResult.Given(List.of());
    private static final GiveResult REFUSED = new GiveResult.Refused(GiveResult.Reason.NO_SPACE);

    private final KitGiver giver = mock(KitGiver.class);
    private final KitManager kits = mock(KitManager.class);
    private final CratesConfig definitions = new CratesConfig();
    private final KitDefinition tools = new KitDefinition("tools");

    private ServerMock server;
    private PlayerMock player;
    private CrateItems crates;
    private CrateOpenService service;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        Plugin plugin = MockBukkit.createMockPlugin();
        player = server.addPlayer();
        when(kits.getKit(anyString())).thenReturn(Optional.empty());
        when(kits.getKit("tools")).thenReturn(Optional.of(tools));
        crates = new CrateItems(plugin, new FakeTexts(), new LegacyItemText());
        service = new CrateOpenService(crates, definitions, kits, giver);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void exactlyOneCrateIsConsumedOnSuccess() {
        hold(crate("tools", "Regular", 3));
        when(giver.give(any())).thenReturn(GIVEN);

        CrateOpenService.Result result = service.open(player, EquipmentSlot.HAND);

        assertThat(result.outcome()).isEqualTo(CrateOpenService.Outcome.OPENED);
        assertThat(result.kit()).contains(tools);
        assertThat(held().getAmount()).isEqualTo(2);
        assertThat(crates.read(held())).contains(new CrateTag("tools", "Regular"));
    }

    @Test
    void theLastCrateLeavesAnEmptyHand() {
        hold(crate("tools", "Regular", 1));
        when(giver.give(any())).thenReturn(GIVEN);

        service.open(player, EquipmentSlot.HAND);

        assertThat(held()).matches(item -> item == null || item.getType() == Material.AIR);
    }

    @Test
    void crateIsNotConsumedWhenGiveIsRefused() {
        hold(crate("tools", "Regular", 3));
        when(giver.give(any())).thenReturn(REFUSED);

        CrateOpenService.Result result = service.open(player, EquipmentSlot.HAND);

        assertThat(result.outcome()).isEqualTo(CrateOpenService.Outcome.REFUSED);
        assertThat(result.give()).contains(REFUSED);
        assertThat(held().getAmount()).isEqualTo(3);
    }

    @Test
    void theCrateIsStillInTheHandWhileTheGivePipelineRuns() {
        hold(crate("tools", "Regular", 3));
        AtomicInteger seenByTheGiver = new AtomicInteger();
        when(giver.give(any())).thenAnswer(invocation -> {
            seenByTheGiver.set(held().getAmount());
            return GIVEN;
        });

        service.open(player, EquipmentSlot.HAND);

        assertThat(seenByTheGiver).hasValue(3);
        assertThat(held().getAmount()).isEqualTo(2);
    }

    @Test
    void nonCrateItemIsRejected() {
        hold(new ItemStack(Material.CHEST, 3));

        assertThat(service.open(player, EquipmentSlot.HAND).outcome())
                .isEqualTo(CrateOpenService.Outcome.NOT_A_CRATE);
        assertThat(held().getAmount()).isEqualTo(3);
        verifyNoInteractions(giver);
    }

    @Test
    void anEmptyHandIsRejected() {
        assertThat(service.open(player, EquipmentSlot.HAND).outcome())
                .isEqualTo(CrateOpenService.Outcome.NOT_A_CRATE);
        verifyNoInteractions(giver);
    }

    @Test
    void aCrateForAKitThatNoLongerExistsIsKept() {
        hold(crate("deleted", "Regular", 2));

        assertThat(service.open(player, EquipmentSlot.HAND).outcome())
                .isEqualTo(CrateOpenService.Outcome.UNKNOWN_KIT);
        assertThat(held().getAmount()).isEqualTo(2);
        verifyNoInteractions(giver);
    }

    @Test
    void aCrateWhoseTypeIsGoneIsKept() {
        hold(crates.create(tools, CrateDefinitionEntry.of("Retired", 1, 1), 2));

        assertThat(service.open(player, EquipmentSlot.HAND).outcome())
                .isEqualTo(CrateOpenService.Outcome.UNKNOWN_TYPE);
        assertThat(held().getAmount()).isEqualTo(2);
        verifyNoInteractions(giver);
    }

    /**
     * Design 7 row 3: the legacy plugin passed the multiplier as the item count and dropped the
     * crate's own item count. A Regular crate gives three of the kit's rewards, once.
     */
    @Test
    void crateHonoursItemCount() {
        hold(crate("tools", "Regular", 1));
        when(giver.give(any())).thenReturn(GIVEN);

        service.open(player, EquipmentSlot.HAND);

        assertThat(request()).satisfies(request -> {
            assertThat(request.source()).isEqualTo(GiveSource.CRATE);
            assertThat(request.kit()).isEqualTo(tools);
            assertThat(request.itemLimit()).isEqualTo(OptionalInt.of(3));
            assertThat(request.multiplier()).isEqualTo(1);
            assertThat(request.ignoreCooldown()).isTrue();
            assertThat(request.ignorePermission()).isTrue();
            assertThat(request.ignoreInventorySpace()).isFalse();
        });
    }

    @Test
    void aMultiplyingCrateAsksForAllItemsTwice() {
        hold(crate("tools", "Insane", 1));
        when(giver.give(any())).thenReturn(GIVEN);

        service.open(player, EquipmentSlot.HAND);

        assertThat(request().itemLimit()).isEqualTo(OptionalInt.empty());
        assertThat(request().multiplier()).isEqualTo(2);
    }

    @Test
    void aSlotEmptiedByTheGiveIsReportedAndNothingElseIsTaken() {
        hold(crate("tools", "Regular", 3));
        when(giver.give(any())).thenAnswer(invocation -> {
            player.getInventory().setItem(EquipmentSlot.HAND, new ItemStack(Material.DIAMOND, 5));
            return GIVEN;
        });

        assertThat(service.open(player, EquipmentSlot.HAND).outcome())
                .isEqualTo(CrateOpenService.Outcome.SLOT_CHANGED);
        assertThat(held()).isEqualTo(new ItemStack(Material.DIAMOND, 5));
    }

    @Test
    void theOffHandIsItsOwnSlot() {
        player.getInventory().setItem(EquipmentSlot.OFF_HAND, crate("tools", "Regular", 2));
        when(giver.give(any())).thenReturn(GIVEN);

        assertThat(service.open(player, EquipmentSlot.HAND).outcome())
                .isEqualTo(CrateOpenService.Outcome.NOT_A_CRATE);
        assertThat(service.open(player, EquipmentSlot.OFF_HAND).outcome())
                .isEqualTo(CrateOpenService.Outcome.OPENED);
        assertThat(player.getInventory().getItem(EquipmentSlot.OFF_HAND).getAmount()).isEqualTo(1);
    }

    /**
     * The mirror of the key rule, and deliberate for the same reason: a give that throws part-way
     * leaves the crate with the player rather than charging him for a partial reward.
     */
    @Test
    void aGiveThatThrowsPartWayThroughDeliberatelyLeavesTheCrateWithThePlayer() {
        hold(crate("tools", "Regular", 3));
        when(giver.give(any()))
                .thenThrow(new IllegalStateException("two of three rewards delivered, then delivery failed"));

        assertThatThrownBy(() -> service.open(player, EquipmentSlot.HAND))
                .isInstanceOf(IllegalStateException.class);

        assertThat(held().getAmount()).isEqualTo(3);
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

    private ItemStack crate(String kitKey, String definitionName, int amount) {
        Kit kit = kitKey.equals("tools") ? tools : new KitDefinition(kitKey);
        return crates.create(kit, definition(definitionName), amount);
    }

    private CrateDefinition definition(String name) {
        return definitions.get(name).orElseThrow();
    }
}
