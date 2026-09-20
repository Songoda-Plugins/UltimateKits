package com.songoda.ultimatekits;

import com.songoda.core.SongodaPlugin;
import com.songoda.ultimatekits.api.UltimateKitsApi;
import com.songoda.ultimatekits.api.UltimateKitsApiImpl;
import com.songoda.ultimatekits.api.UltimateKitsProvider;
import com.songoda.ultimatekits.block.KitBlockManagerImpl;
import com.songoda.ultimatekits.cooldown.CooldownManagerImpl;
import com.songoda.ultimatekits.kit.KitManagerImpl;
import com.songoda.ultimatekits.persistence.WriteQueue;
import com.songoda.ultimatekits.reward.PendingRewardsImpl;
import com.songoda.ultimatekits.startup.DefaultKits;
import com.songoda.ultimatekits.startup.ImportRunner;
import lombok.Getter;
import net.vortexdevelopment.vinject.annotation.Inject;
import net.vortexdevelopment.vinject.annotation.component.Root;
import net.vortexdevelopment.vinject.annotation.template.TemplateDependency;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.ServicePriority;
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
                        version = "5.0.0-SNAPSHOT"
                )
        }
)
public final class UltimateKits extends SongodaPlugin {

    private static final int BSTATS_PLUGIN_ID = 4198;

    @Inject
    private UltimateKitsApiImpl api;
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

    @Override
    protected void verifyLicense() {

    }

    @Override
    public void onPreComponentLoad() {

    }

    @Override
    public void onPluginLoad() {
        initDatabase();
    }

    @Override
    protected void onPluginEnable() {
        loadKitBlocks();
        kitManager.addDeletionListener(cooldowns::forgetKit);
        new ImportRunner(List.of(new DefaultKits(kitManager)), getLogger()).runAll();
        UltimateKitsProvider.register(api);
        getServer().getServicesManager().register(UltimateKitsApi.class, api, this, ServicePriority.Normal);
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
     * The write queue is closed last: it drains on close, and everything above it still writes.
     */
    @Override
    protected void onPluginDisable() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            pendingRewards.deliverAll(player);
        }
        getServer().getServicesManager().unregisterAll(this);
        UltimateKitsProvider.unregister();
        writeQueue.close();
    }

    @Override
    protected @Nullable Integer getBstatsPluginId() {
        return BSTATS_PLUGIN_ID;
    }
}
