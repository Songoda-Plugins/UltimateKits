package com.songoda.ultimatekits;

import com.songoda.core.vortexcore.compatibility.folia.SchedulerUtils;
import com.songoda.ultimatekits.block.decor.DisplayItemTag;
import com.songoda.ultimatekits.config.GeneralSettings;
import com.songoda.ultimatekits.config.HologramSettings;
import com.songoda.ultimatekits.config.InterfaceSettings;
import com.songoda.ultimatekits.config.ParticleSettings;
import com.songoda.ultimatekits.config.Settings;
import com.songoda.ultimatekits.crate.CrateItems;
import com.songoda.ultimatekits.cooldown.CooldownManagerImpl;
import com.songoda.ultimatekits.cooldown.CooldownRepository;
import com.songoda.ultimatekits.economy.Economy;
import com.songoda.ultimatekits.economy.EconomyProvider;
import com.songoda.ultimatekits.gui.MenuContext;
import com.songoda.ultimatekits.gui.player.PreviewModel;
import com.songoda.ultimatekits.gui.player.RoulettePresenter;
import com.songoda.ultimatekits.key.KeyItems;
import com.songoda.ultimatekits.kit.PaperItemCodec;
import com.songoda.ultimatekits.persistence.WriteQueue;
import com.songoda.ultimatekits.reward.ArmorEquipper;
import com.songoda.ultimatekits.reward.GiveMessages;
import com.songoda.ultimatekits.reward.KitGiverImpl;
import com.songoda.ultimatekits.reward.PendingRewardRepository;
import com.songoda.ultimatekits.reward.PendingRewardsImpl;
import com.songoda.ultimatekits.reward.RewardBlobCodec;
import com.songoda.ultimatekits.reward.RewardDeliverer;
import com.songoda.ultimatekits.reward.RewardRoller;
import com.songoda.ultimatekits.reward.RewardSelector;
import net.vortexdevelopment.vinject.annotation.Bean;
import net.vortexdevelopment.vinject.annotation.component.Service;
import net.vortexdevelopment.vinject.annotation.lifecycle.PostConstruct;

import java.time.Clock;
import java.util.Random;
import java.util.concurrent.Executor;

/**
 * Builds the collaborators VInject cannot construct itself. Its {@code @PostConstruct} runs while
 * the container is still registering beans, which is before any {@code @Component} exists, so
 * everything it asks for is a repository, a YAML configuration or the plugin itself.
 */
@Service
public final class UltimateKitsWiring {

    private Executor mainThread;
    private WriteQueue writeQueue;
    private Settings settings;
    private CooldownManagerImpl cooldowns;
    private PendingRewardsImpl pendingRewards;
    private KitGiverImpl giver;
    private GiveMessages giveMessages;
    private Economy economy;
    private MenuContext menus;
    private DisplayItemTag displayItemTag;
    private KeyItems keyItems;
    private CrateItems crateItems;

    @PostConstruct
    void build(UltimateKits plugin, GeneralSettings general, InterfaceSettings userInterface,
               HologramSettings holograms, ParticleSettings particles,
               CooldownRepository cooldownRepository, PendingRewardRepository pendingRepository) {
        mainThread = runnable -> SchedulerUtils.runTask(plugin, runnable);
        Random random = new Random();
        displayItemTag = new DisplayItemTag(plugin);

        writeQueue = new WriteQueue();
        settings = new Settings(general, userInterface, holograms, particles);
        economy = new EconomyProvider(settings);
        cooldowns = new CooldownManagerImpl(cooldownRepository, writeQueue, Clock.systemUTC(), mainThread);
        RewardDeliverer deliverer = new RewardDeliverer(economy, new ArmorEquipper(), settings, plugin.getLogger());
        pendingRewards = new PendingRewardsImpl(pendingRepository, new RewardBlobCodec(new PaperItemCodec()),
                deliverer, writeQueue, mainThread);
        menus = MenuContext.create(plugin, settings);
        giver = new KitGiverImpl(cooldowns, cooldowns, economy, new RewardSelector(new RewardRoller(random), random),
                deliverer, roulettePresenter(), pendingRewards, settings, plugin.getServer().getPluginManager());
        giveMessages = new GiveMessages(cooldowns, settings);
        keyItems = new KeyItems(plugin, settings, menus.texts(), menus.itemText());
        crateItems = new CrateItems(plugin, menus.texts(), menus.itemText());
    }

    /**
     * The only branch on a kit's animation lives in {@code KitGiverImpl}; this decides what a
     * ROULETTE kit's already-chosen reward is shown with.
     */
    private RoulettePresenter roulettePresenter() {
        return new RoulettePresenter(menus,
                new PreviewModel(settings, economy, menus.texts(), menus.itemText()), settings);
    }

    @Bean
    MenuContext menus() {
        return menus;
    }

    @Bean
    Executor mainThread() {
        return mainThread;
    }

    @Bean
    WriteQueue writeQueue() {
        return writeQueue;
    }

    @Bean
    Settings settings() {
        return settings;
    }

    @Bean
    Economy economy() {
        return economy;
    }

    @Bean
    CooldownManagerImpl cooldowns() {
        return cooldowns;
    }

    @Bean
    PendingRewardsImpl pendingRewards() {
        return pendingRewards;
    }

    @Bean
    KitGiverImpl giver() {
        return giver;
    }

    @Bean
    GiveMessages giveMessages() {
        return giveMessages;
    }

    @Bean
    DisplayItemTag displayItemTag() {
        return displayItemTag;
    }

    @Bean
    KeyItems keyItems() {
        return keyItems;
    }

    @Bean
    CrateItems crateItems() {
        return crateItems;
    }
}
