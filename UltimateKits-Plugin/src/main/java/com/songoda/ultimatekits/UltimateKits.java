package com.songoda.ultimatekits;

import com.songoda.core.SongodaPlugin;
import com.songoda.core.compatibility.KnownServerVersions;
import com.songoda.core.hooks.plugin.vault.EconomyHook;
import com.songoda.ultimatekits.api.give.KitGiver;
import com.songoda.ultimatekits.block.KitBlockManagerImpl;
import com.songoda.ultimatekits.block.decor.Decor;
import com.songoda.ultimatekits.block.decor.DecorLifecycle;
import com.songoda.ultimatekits.block.decor.DisplayItemDecor;
import com.songoda.ultimatekits.block.decor.DisplayItemTag;
import com.songoda.ultimatekits.block.decor.HologramDecor;
import com.songoda.ultimatekits.block.decor.ParticleDecor;
import com.songoda.ultimatekits.block.decor.WorldListener;
import com.songoda.ultimatekits.config.Settings;
import com.songoda.ultimatekits.economy.Economy;
import com.songoda.ultimatekits.economy.VaultHookListener;
import com.songoda.ultimatekits.gui.MenuContext;
import com.songoda.ultimatekits.gui.admin.KitEditor;
import com.songoda.ultimatekits.cooldown.CooldownManagerImpl;
import com.songoda.ultimatekits.kit.KitDirectory;
import com.songoda.ultimatekits.kit.KitManagerImpl;
import com.songoda.ultimatekits.listener.StarterKitListener;
import com.songoda.ultimatekits.persistence.WriteQueue;
import com.songoda.ultimatekits.reward.PendingRewardsImpl;
import com.songoda.ultimatekits.startup.DefaultKits;
import com.songoda.ultimatekits.startup.ImportRunner;
import com.songoda.ultimatekits.startup.LegacyDatabaseMigration;
import com.songoda.ultimatekits.startup.LegacyPluginDataMigrator;
import lombok.Getter;
import net.vortexdevelopment.vinject.annotation.Inject;
import net.vortexdevelopment.vinject.annotation.component.Root;
import net.vortexdevelopment.vinject.annotation.template.TemplateDependency;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

@Getter
@Root(
        packageName = "com.songoda.ultimatekits",
        createInstance = false,
        templateDependencies = {
                @TemplateDependency(
                        groupId = "com.songoda",
                        artifactId = "SongodaCore",
                        version = "latest"
                )
        }
)
public final class UltimateKits extends SongodaPlugin {

    private static final int BSTATS_PLUGIN_ID = 4198;

    @Inject
    private KitManagerImpl kitManager;
    @Inject
    private KitBlockManagerImpl kitBlocks;
    @Inject
    private CooldownManagerImpl cooldowns;
    @Inject
    private PendingRewardsImpl pendingRewards;
    @Inject
    private WriteQueue writeQueue;
    @Inject
    private Settings settings;
    @Inject
    private Economy economy;
    @Inject
    private MenuContext menuContext;
    @Inject
    private DisplayItemTag displayItemTag;
    @Inject
    private KitEditor kitEditor;
    @Inject
    private KitGiver giver;

    private DecorLifecycle decor;
    private boolean kitsFolderWasMissing;

    @Override
    protected void verifyLicense() {

    }

    @Override
    public void onPreComponentLoad() {

    }

    @Override
    public void onPluginLoad() {
        kitsFolderWasMissing = KitDirectory.isMissingIn(getDataFolder().toPath());
        boolean migratedLegacyKits = new LegacyPluginDataMigrator(getLogger()).migrate(getDataFolder().toPath());
        if (migratedLegacyKits) {
            kitsFolderWasMissing = false;
        }
        initDatabase(new LegacyDatabaseMigration(getDataFolder().toPath(), getLogger()));
    }

    @Override
    protected void onPluginEnable() {
        hookEconomy();
        startDecorations();
        loadKitBlocks();
        decor.start();
        kitManager.addDeletionListener(cooldowns::forgetKit);
        new ImportRunner(List.of(new DefaultKits(kitManager, kitsFolderWasMissing)), getLogger()).runAll();
        startStarterKit();
    }

    private void hookEconomy() {
        VaultHookListener vault = new VaultHookListener(EconomyHook::init);
        vault.hookIfPresent(getServer().getPluginManager());
        getServer().getPluginManager().registerEvents(vault, this);
    }

    /**
     * Built here rather than injected as a {@code @RegisterListener} so it can share the same
     * {@code registerReloadHook} used by {@link #startDecorations()}: the one warning for an
     * unknown starter kit belongs to config load and reload, never to a join. Started after the
     * importers, so a first start does not warn about the kit they are about to create.
     */
    private void startStarterKit() {
        StarterKitListener starterKit = new StarterKitListener(this, kitManager, giver, settings);
        getServer().getPluginManager().registerEvents(starterKit, this);
        registerReloadHook(starterKit);
    }

    /**
     * Built here rather than in the container because the decorations read the managers the
     * container is still assembling. Registered before the blocks are read so the listener sees
     * every stored block arrive (task 3b obligation 10), which is also what decorates them at
     * startup - there is no second pass.
     */
    private void startDecorations() {
        decor = new DecorLifecycle(this, kitBlocks, List.<Decor>of(
                new HologramDecor(kitManager, settings, menuContext.texts(), economy),
                new DisplayItemDecor(this, kitManager, displayItemTag),
                new ParticleDecor(this, settings)));
        kitBlocks.addListener(decor);
        kitManager.addListener(decor::onKitChanged);
        registerReloadHook(decor);
        getServer().getPluginManager().registerEvents(new WorldListener(decor), this);
    }

    /**
     * Design 6.7: running on with no kit blocks would let the next bind or unbind write the empty
     * set back over rows that are still in the database. The failure leaves this method, because
     * the core only reports an enable as failed when it catches one.
     */
    private void loadKitBlocks() {
        try {
            kitBlocks.loadAll();
        } catch (RuntimeException e) {
            throw new IllegalStateException("Could not read the kit blocks from the database;"
                    + " refusing to enable so the stored blocks are not overwritten", e);
        }
    }

    /**
     * The core's {@code GuiManager.disable()} has already closed every open menu by the time this
     * runs, so an editor on screen has handed its items back; {@code closeAll} is for a session
     * that somehow survived that. The write queue is closed last: it drains on close, and
     * everything above it still writes.
     */
    @Override
    protected void onPluginDisable() {
        if (writeQueue == null) {
            // the core also calls this when enabling failed before the container was built
            return;
        }
        kitEditor.closeAll();
        if (decor != null) {
            decor.shutdown();
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            // on Folia a player this thread does not own keeps the reward owed until the next join
            Regions.run(this, player, () -> pendingRewards.deliverAll(player));
        }
        writeQueue.close();
    }

    @Override
    protected @NotNull KnownServerVersions getMinimumServerVersion() {
        return KnownServerVersions.V1_18_2;
    }

    @Override
    protected @Nullable Integer getBstatsPluginId() {
        return BSTATS_PLUGIN_ID;
    }
}
