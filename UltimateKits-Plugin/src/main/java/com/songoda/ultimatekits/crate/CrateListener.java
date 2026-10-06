package com.songoda.ultimatekits.crate;

import com.songoda.core.vortexcore.text.MiniMessagePlaceholder;
import com.songoda.core.vortexcore.text.lang.Lang;
import com.songoda.core.vortexcore.vinject.annotation.RegisterListener;
import com.songoda.ultimatekits.api.block.BlockPosition;
import com.songoda.ultimatekits.api.block.KitBlockManager;
import com.songoda.ultimatekits.api.give.GiveSource;
import com.songoda.ultimatekits.api.kit.Kit;
import com.songoda.ultimatekits.api.kit.KitManager;
import com.songoda.ultimatekits.gui.Menus;
import com.songoda.ultimatekits.reward.GiveMessages;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.logging.Logger;

/**
 * Spec 3.7: a crate opens on a right click anywhere and previews its kit on a left click. The
 * event is cancelled either way, so the chest a crate is made of is never placed. A kit block
 * under the cursor leaves the click alone; {@code KitBlockListener} checks the hand for a crate.
 */
@RegisterListener
public final class CrateListener implements Listener {

    private static final Logger LOGGER = Logger.getLogger(CrateListener.class.getName());

    private final CrateItems crateItems;
    private final CrateOpenService crates;
    private final KitManager kits;
    private final KitBlockManager blocks;
    private final GiveMessages giveMessages;
    private final Menus menus;

    public CrateListener(CrateItems crateItems, CrateOpenService crates, KitManager kits,
                         KitBlockManager blocks, GiveMessages giveMessages, Menus menus) {
        this.crateItems = crateItems;
        this.crates = crates;
        this.kits = kits;
        this.blocks = blocks;
        this.giveMessages = giveMessages;
        this.menus = menus;
    }

    /**
     * Not {@code ignoreCancelled}: Bukkit reports a click into the air as cancelled from birth,
     * because there is no block to interact with, so an ignoring handler would never see a crate
     * opened in the open air.
     */
    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        EquipmentSlot hand = event.getHand();
        Action action = event.getAction();
        if (hand == null || action == Action.PHYSICAL) {
            return;
        }
        Optional<CrateTag> tag = crateItems.read(event.getPlayer().getInventory().getItem(hand));
        if (tag.isEmpty()) {
            return;
        }
        event.setCancelled(true);
        if (hand == EquipmentSlot.OFF_HAND && isKitBlock(event.getClickedBlock())) {
            return;
        }
        if (action == Action.LEFT_CLICK_AIR || action == Action.LEFT_CLICK_BLOCK) {
            preview(event.getPlayer(), tag.get());
            return;
        }
        open(event.getPlayer(), hand, tag.get());
    }

    /**
     * Every outcome that carries a give result has been messaged already; the rest name what is
     * wrong with the item. {@code NOT_A_CRATE} cannot happen - the tag was read one statement
     * before the service re-read it - so it is logged rather than given a message that would be
     * wrong for it.
     */
    private void open(Player player, EquipmentSlot hand, CrateTag tag) {
        CrateOpenService.Result result = crates.open(player, hand);
        if (result.give().isPresent()) {
            giveMessages.send(player, result.kit().orElseThrow(), GiveSource.CRATE, result.give().get());
            return;
        }
        switch (result.outcome()) {
            case UNKNOWN_KIT -> unknownKit(player, tag);
            case UNKNOWN_TYPE -> Lang.send(player, "General.Unusable Crate");
            default -> LOGGER.warning(() -> "Crate of " + player.getName() + " answered "
                    + result.outcome() + " with no give result, which should not be reachable");
        }
    }

    private void preview(Player player, CrateTag tag) {
        Optional<Kit> kit = kits.getKit(tag.kitKey());
        if (kit.isEmpty()) {
            unknownKit(player, tag);
            return;
        }
        menus.openPreview(player, kit.get());
    }

    /**
     * A vanilla client repeats a right click with the off hand when the main hand had nothing to
     * do with the block, which is true of any kit block that is not a container - and the main
     * hand has opened that block's menu by then. Only a crate in the main hand wins over a kit
     * block.
     */
    private boolean isKitBlock(@Nullable Block block) {
        return block != null && blocks.getBlock(BlockPosition.of(block)).isPresent();
    }

    private void unknownKit(Player player, CrateTag tag) {
        Lang.send(player, "Commands.Unknown Kit", new MiniMessagePlaceholder("kit", tag.kitKey()));
    }
}
