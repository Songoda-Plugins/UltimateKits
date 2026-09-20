package com.songoda.ultimatekits.reward;

import com.songoda.ultimatekits.api.kit.Kit;
import com.songoda.ultimatekits.api.kit.KitItem;
import org.bukkit.entity.Player;

import java.util.List;

public interface RewardPresenter {

    void present(Player player, Kit kit, List<KitItem> rewards, Runnable deliver);
}
