package com.songoda.ultimatekits.gui.player;

import com.songoda.ultimatekits.api.kit.Kit;
import com.songoda.ultimatekits.api.kit.KitItem;
import com.songoda.ultimatekits.config.GeneralSettingsView;
import com.songoda.ultimatekits.gui.MenuContext;
import com.songoda.ultimatekits.reward.RewardPresenter;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.UUID;

/**
 * Binds the roulette animation to the give pipeline. The pipeline has already chosen and
 * recorded the rewards; a kit whose rewards cannot be drawn is simply handed over without a show.
 */
public final class RoulettePresenter implements RewardPresenter {

    private final MenuContext context;
    private final PreviewModel previewModel;
    private final GeneralSettingsView settings;

    public RoulettePresenter(MenuContext context, PreviewModel previewModel, GeneralSettingsView settings) {
        this.context = context;
        this.previewModel = previewModel;
        this.settings = settings;
    }

    @Override
    public void present(Player player, Kit kit, List<KitItem> rewards, Runnable deliver) {
        List<KitItem> items = kit.items();
        if (items.isEmpty() || rewards.isEmpty()) {
            deliver.run();
            return;
        }
        List<ItemStack> strip = items.stream().map(item -> previewModel.icon(item, player)).toList();
        spin(player, new Spins(kit, strip, items, rewards, deliver), 0);
    }

    /**
     * A multiplier buys one reward per spin (design 4.3, rule 4), so the spins run back to back
     * and only the last one hands over - the rewards are owed as one pending entry.
     */
    private void spin(Player viewer, Spins spins, int index) {
        boolean last = index == spins.rewards().size() - 1;
        UUID viewerId = viewer.getUniqueId();
        Runnable next = last ? spins.deliver() : () -> spinAgain(viewerId, spins, index + 1);
        new RouletteGui(context, spins.kit(), spins.strip(),
                winnerIndex(spins.items(), spins.rewards().get(index)),
                settings.rouletteDurationMultiplier(), viewer, next).show(viewer);
    }

    /**
     * The viewer is looked up again rather than carried between spins; one who left in the
     * meantime keeps the rest of the rewards owed for his next join.
     */
    private void spinAgain(UUID viewerId, Spins spins, int index) {
        Player viewer = Bukkit.getPlayer(viewerId);
        if (viewer != null) {
            spin(viewer, spins, index);
        }
    }

    private static int winnerIndex(List<KitItem> items, KitItem winner) {
        return Math.max(0, items.indexOf(winner));
    }

    private record Spins(Kit kit, List<ItemStack> strip, List<KitItem> items, List<KitItem> rewards,
                         Runnable deliver) {}
}
