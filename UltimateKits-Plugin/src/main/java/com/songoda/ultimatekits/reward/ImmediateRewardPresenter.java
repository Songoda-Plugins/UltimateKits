package com.songoda.ultimatekits.reward;

import com.songoda.ultimatekits.api.kit.Kit;
import com.songoda.ultimatekits.api.kit.KitItem;
import net.vortexdevelopment.vinject.annotation.component.Component;
import org.bukkit.entity.Player;

import java.util.List;

@Component
public final class ImmediateRewardPresenter implements RewardPresenter {

    @Override
    public void present(Player player, Kit kit, List<KitItem> rewards, Runnable deliver) {
        deliver.run();
    }
}
