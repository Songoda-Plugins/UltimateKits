package com.songoda.ultimatekits.gui.player;

import com.songoda.ultimatekits.api.kit.KitItem;
import com.songoda.ultimatekits.api.kit.RewardOptions;
import com.songoda.ultimatekits.config.GeneralSettingsView;
import com.songoda.ultimatekits.economy.Economy;
import com.songoda.ultimatekits.economy.NoEconomy;
import com.songoda.ultimatekits.gui.FakeTexts;
import com.songoda.ultimatekits.gui.LegacyItemText;
import com.songoda.ultimatekits.kit.KitDefinition;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PreviewModelTest {

    private final GeneralSettingsView settings = mock(GeneralSettingsView.class);
    private final Economy economy = new NoEconomy(settings);
    private final FakeTexts texts = new FakeTexts()
            .with("Gui.Preview.Chance Lore", "chance <value>%")
            .with("Gui.Preview.Money Item Name", "money <amount>")
            .with("Gui.Preview.Command Item Name", "a command");
    private final Player viewer = mock(Player.class);

    private PreviewModel model;

    @BeforeEach
    void setUp() {
        MockBukkit.mock();
        model = new PreviewModel(settings, economy, texts, new LegacyItemText());
        when(settings.showCommandsInPreview()).thenReturn(true);
        when(settings.showChanceInPreview()).thenReturn(true);
        when(settings.currencySymbol()).thenReturn("$");
        when(viewer.getName()).thenReturn("Notch");
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void aDisplayItemIsShownInsteadOfTheReward() {
        KitItem reward = new KitItem.ItemReward(new ItemStack(Material.DIAMOND_SWORD),
                options(0, new ItemStack(Material.BARRIER), null, null));

        assertThat(model.icon(reward, viewer).getType()).isEqualTo(Material.BARRIER);
    }

    @Test
    void theDisplayNameAndLoreReplaceTheRewardsOwn() {
        KitItem reward = new KitItem.ItemReward(named(Material.DIAMOND_SWORD, "Sharp thing"),
                options(0, null, "A sword", "For <PLAYER>"));

        ItemMeta meta = model.icon(reward, viewer).getItemMeta();

        assertThat(meta.getDisplayName()).isEqualTo("A sword");
        assertThat(meta.getLore()).containsExactly("For Notch");
    }

    @Test
    void theChanceIsShownOnlyWhenItIsNotACertainty() {
        assertThat(loreOf(item(50))).startsWith("chance 50%");
        assertThat(loreOf(item(100))).isNull();
        assertThat(loreOf(item(0))).isNull();
    }

    @Test
    void theChanceStaysHiddenWhenTheSettingIsOff() {
        when(settings.showChanceInPreview()).thenReturn(false);

        assertThat(loreOf(item(50))).isNull();
    }

    @Test
    void theChanceGoesInFrontOfTheRewardsOwnLore() {
        ItemStack sword = named(Material.DIAMOND_SWORD, "Sharp thing");
        ItemMeta meta = sword.getItemMeta();
        meta.setLore(List.of("Made of diamond"));
        sword.setItemMeta(meta);

        ItemStack icon = model.icon(new KitItem.ItemReward(sword, options(25, null, null, null)), viewer);

        assertThat(icon.getItemMeta().getLore()).containsExactly("chance 25%", "Made of diamond");
    }

    @Test
    void thePlayerPlaceholderIsFilledInTheRewardsOwnText() {
        ItemStack book = named(Material.WRITTEN_BOOK, "Deed of {PLAYER}");
        ItemMeta meta = book.getItemMeta();
        meta.setLore(List.of("Belongs to <PLAYER>"));
        book.setItemMeta(meta);

        ItemMeta shown = model.icon(new KitItem.ItemReward(book, RewardOptions.defaults()), viewer).getItemMeta();

        assertThat(shown.getDisplayName()).isEqualTo("Deed of Notch");
        assertThat(shown.getLore()).containsExactly("Belongs to Notch");
    }

    @Test
    void commandsAndMoneyAreShownAsPaper() {
        KitItem command = new KitItem.CommandReward("give {player} bread", RewardOptions.defaults());
        KitItem money = new KitItem.MoneyReward(new BigDecimal("500"), RewardOptions.defaults());

        ItemStack commandIcon = model.icon(command, viewer);
        ItemStack moneyIcon = model.icon(money, viewer);

        assertThat(commandIcon.getType()).isEqualTo(Material.PAPER);
        assertThat(commandIcon.getItemMeta().getDisplayName()).isEqualTo("a command");
        assertThat(moneyIcon.getItemMeta().getDisplayName()).isEqualTo("money $500");
    }

    @Test
    void commandsAndMoneyDisappearWhenTheSettingIsOff() {
        when(settings.showCommandsInPreview()).thenReturn(false);
        KitDefinition kit = new KitDefinition("tools");
        kit.setItems(List.of(new KitItem.ItemReward(new ItemStack(Material.DIAMOND), RewardOptions.defaults()),
                new KitItem.CommandReward("say hi", RewardOptions.defaults()),
                new KitItem.MoneyReward(BigDecimal.TEN, RewardOptions.defaults())));

        assertThat(model.previewItems(kit, viewer)).extracting(ItemStack::getType)
                .containsExactly(Material.DIAMOND);
    }

    private List<String> loreOf(KitItem reward) {
        return model.icon(reward, viewer).getItemMeta().getLore();
    }

    private static KitItem item(int chance) {
        return new KitItem.ItemReward(new ItemStack(Material.DIAMOND), options(chance, null, null, null));
    }

    private static RewardOptions options(int chance, ItemStack displayItem, String name, String lore) {
        return new RewardOptions(chance, Optional.ofNullable(displayItem),
                Optional.ofNullable(name), Optional.ofNullable(lore));
    }

    private static ItemStack named(Material material, String name) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(name);
        item.setItemMeta(meta);
        return item;
    }
}
