package com.songoda.ultimatekits.reward;

import com.songoda.core.vortexcore.text.MiniMessagePlaceholder;
import com.songoda.core.vortexcore.text.lang.Lang;
import com.songoda.ultimatekits.api.kit.Kit;
import com.songoda.ultimatekits.api.kit.KitItem;
import com.songoda.ultimatekits.config.GeneralSettingsView;
import com.songoda.ultimatekits.economy.Economy;
import com.songoda.ultimatekits.kit.KitDefinition;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Item;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.MockedStatic;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RewardDelivererTest {

    private final Economy economy = mock(Economy.class);
    private final GeneralSettingsView settings = mock(GeneralSettingsView.class);
    private final Kit kit = new KitDefinition("tools");

    private final List<LogRecord> logged = new ArrayList<>();

    private ServerMock server;
    private PlayerMock player;
    private MockedStatic<Lang> lang;
    private RewardDeliverer deliverer;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        player = server.addPlayer("Steve");
        lang = mockStatic(Lang.class);
        deliverer = new RewardDeliverer(economy, new ArmorEquipper(), settings, recordingLogger());
    }

    @AfterEach
    void tearDown() {
        lang.close();
        MockBukkit.unmock();
    }

    @Test
    void itemPlaceholdersAreReplacedInNameAndLore() {
        ItemStack stone = new ItemStack(Material.STONE);
        ItemMeta meta = stone.getItemMeta();
        meta.setDisplayName("Gift for {player}");
        meta.setLore(List.of("Belongs to <PLAYER>", "Signed {PLAYER}"));
        stone.setItemMeta(meta);

        deliverer.deliver(player, kit, List.of(Rewards.item(stone)));

        ItemMeta delivered = player.getInventory().getItem(0).getItemMeta();
        assertThat(delivered.getDisplayName()).isEqualTo("Gift for Steve");
        assertThat(delivered.getLore()).containsExactly("Belongs to Steve", "Signed Steve");
    }

    @Test
    void theStoredRewardItemIsNotMutatedByPlaceholderReplacement() {
        ItemStack stone = new ItemStack(Material.STONE);
        ItemMeta meta = stone.getItemMeta();
        meta.setDisplayName("Gift for {player}");
        stone.setItemMeta(meta);

        deliverer.deliver(player, kit, List.of(Rewards.item(stone)));

        assertThat(stone.getItemMeta().getDisplayName()).isEqualTo("Gift for {player}");
    }

    @Test
    void overflowIsDroppedAtThePlayersFeet() {
        fillInventory();

        deliverer.deliver(player, kit, List.of(Rewards.item(new ItemStack(Material.DIAMOND))));

        List<Item> dropped = player.getWorld().getEntities().stream()
                .filter(Item.class::isInstance)
                .map(Item.class::cast)
                .toList();
        assertThat(dropped).hasSize(1);
        assertThat(dropped.get(0).getItemStack().getType()).isEqualTo(Material.DIAMOND);
    }

    @Test
    void armourIsEquippedWhenAutoEquipIsEnabled() {
        when(settings.autoEquipArmor()).thenReturn(true);

        deliverer.deliver(player, kit, List.of(Rewards.item(new ItemStack(Material.DIAMOND_HELMET))));

        assertThat(player.getInventory().getHelmet()).isNotNull();
        assertThat(player.getInventory().getItem(0)).isNull();
    }

    @Test
    void armourGoesIntoTheInventoryWhenAutoEquipIsDisabled() {
        when(settings.autoEquipArmor()).thenReturn(false);

        deliverer.deliver(player, kit, List.of(Rewards.item(new ItemStack(Material.DIAMOND_HELMET))));

        assertThat(player.getInventory().getHelmet()).isNull();
        assertThat(player.getInventory().getItem(0)).isNotNull();
    }

    @Test
    void moneyIsDepositedAndAnnounced() {
        when(economy.deposit(player, BigDecimal.valueOf(250.0))).thenReturn(true);
        when(economy.format(BigDecimal.valueOf(250.0))).thenReturn("$250");

        deliverer.deliver(player, kit, List.of(Rewards.money(250.0)));

        verify(economy).deposit(player, BigDecimal.valueOf(250.0));
        lang.verify(() -> Lang.send(eq(player), eq("General.Money Received"), any(MiniMessagePlaceholder[].class)));
    }

    @Test
    void aRefusedDepositIsLoggedWithTheKitKeyAndTheAmountInsteadOfAnnounced() {
        when(economy.deposit(any(), any())).thenReturn(false);

        deliverer.deliver(player, kit, List.of(Rewards.money(250.0)));

        lang.verifyNoInteractions();
        assertThat(loggedMessages()).anySatisfy(message ->
                assertThat(message).contains("tools").contains("250").contains("Steve"));
    }

    @Test
    void aFailingCommandDoesNotStopTheMoneyReward() {
        when(economy.deposit(player, BigDecimal.valueOf(10.0))).thenReturn(true);
        when(economy.format(any())).thenReturn("$10");

        List<KitItem> rewards = List.of(Rewards.command("no_such_command {player}"), Rewards.money(10.0));
        deliverer.deliver(player, kit, rewards);

        verify(economy).deposit(player, BigDecimal.valueOf(10.0));
        assertThat(loggedMessages()).anySatisfy(message ->
                assertThat(message).contains("tools").contains("no_such_command Steve"));
    }

    @Test
    void commandPlaceholdersAreReplacedBeforeDispatch() {
        RecordingCommand command = new RecordingCommand();
        server.getCommandMap().register("uk", command);

        deliverer.deliver(player, kit, List.of(Rewards.command("reward {player} <PLAYER> {PLAYER}")));

        assertThat(command.arguments).containsExactly("Steve", "Steve", "Steve");
    }

    private Logger recordingLogger() {
        Logger logger = Logger.getLogger("RewardDelivererTest-" + UUID.randomUUID());
        logger.setUseParentHandlers(false);
        logger.addHandler(new Handler() {
            @Override
            public void publish(LogRecord record) {
                logged.add(record);
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        });
        return logger;
    }

    private List<String> loggedMessages() {
        return logged.stream().map(LogRecord::getMessage).toList();
    }

    private void fillInventory() {
        for (int slot = 0; slot < player.getInventory().getSize(); slot++) {
            player.getInventory().setItem(slot, new ItemStack(Material.DIAMOND_SWORD));
        }
    }

    private static final class RecordingCommand extends Command {

        private final List<String> arguments = new ArrayList<>();

        private RecordingCommand() {
            super("reward");
        }

        @Override
        public boolean execute(CommandSender sender, String label, String[] args) {
            arguments.addAll(Arrays.asList(args));
            return true;
        }
    }
}
