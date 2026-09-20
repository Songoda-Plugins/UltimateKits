package com.songoda.ultimatekits.block;

import com.songoda.core.vortexcore.text.MiniMessagePlaceholder;
import com.songoda.core.vortexcore.text.lang.Lang;
import com.songoda.core.vortexcore.vinject.annotation.RegisterListener;
import com.songoda.ultimatekits.api.block.BlockPosition;
import com.songoda.ultimatekits.api.block.KitBlock;
import com.songoda.ultimatekits.api.give.GiveRequest;
import com.songoda.ultimatekits.api.give.GiveResult;
import com.songoda.ultimatekits.api.give.GiveSource;
import com.songoda.ultimatekits.api.give.KitGiver;
import com.songoda.ultimatekits.api.kit.Kit;
import com.songoda.ultimatekits.api.kit.KitManager;
import com.songoda.ultimatekits.block.decor.DisplayItemTag;
import com.songoda.ultimatekits.command.Permissions;
import com.songoda.ultimatekits.gui.Menus;
import com.songoda.ultimatekits.reward.GiveMessages;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.InventoryPickupItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.Optional;

/**
 * Turns a click, a break or a pickup near a kit block into the thing the player asked for. The
 * decision itself lives in {@link KitBlockInteraction}; this only resolves the block, protects it
 * and calls the service.
 */
@RegisterListener
public final class KitBlockListener implements Listener {

    private final KitBlockManagerImpl blocks;
    private final KitManager kits;
    private final KitGiver giver;
    private final GiveMessages giveMessages;
    private final Menus menus;
    private final DisplayItemTag displayItems;

    public KitBlockListener(KitBlockManagerImpl blocks, KitManager kits, KitGiver giver,
                            GiveMessages giveMessages, Menus menus, DisplayItemTag displayItems) {
        this.blocks = blocks;
        this.kits = kits;
        this.giver = giver;
        this.giveMessages = giveMessages;
        this.menus = menus;
        this.displayItems = displayItems;
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        Block clicked = event.getClickedBlock();
        if (clicked == null) {
            return;
        }
        BlockPosition position = BlockPosition.of(clicked);
        Optional<KitBlock> bound = blocks.getBlock(position);
        if (bound.isEmpty()) {
            return;
        }
        if (event.getAction() == Action.RIGHT_CLICK_BLOCK) {
            event.setUseInteractedBlock(Event.Result.DENY);
        }
        Player player = event.getPlayer();
        act(player, position, KitBlockInteraction.decide(bound.get().type(), event.getAction(),
                player.isSneaking(), holdsKey(player), player.hasPermission(Permissions.ADMIN),
                event.getHand() == EquipmentSlot.HAND), bound.get().kitKey());
    }

    /**
     * Only a break that really happened unbinds. A protection plugin cancels the event and leaves
     * the block standing; deleting the record then would destroy the binding of a block that is
     * still there.
     */
    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onBreak(BlockBreakEvent event) {
        BlockPosition position = BlockPosition.of(event.getBlock());
        Optional<KitBlock> bound = blocks.getBlock(position);
        if (bound.isEmpty()) {
            return;
        }
        String kitKey = bound.get().kitKey();
        blocks.unbind(position);
        Lang.send(event.getPlayer(), "Commands.Block Unbound",
                new MiniMessagePlaceholder("kit", displayNameOf(kitKey)),
                new MiniMessagePlaceholder("value", Lang.translateBlockName(event.getBlock().getType())));
    }

    /**
     * A block placed against a kit block would sit where the hologram and the floating item are.
     */
    @EventHandler
    public void onPlace(BlockPlaceEvent event) {
        if (blocks.getBlock(BlockPosition.of(event.getBlockAgainst())).isPresent()) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onPickup(EntityPickupItemEvent event) {
        if (displayItems.isDisplayItem(event.getItem())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onHopperPickup(InventoryPickupItemEvent event) {
        if (displayItems.isDisplayItem(event.getItem())) {
            event.setCancelled(true);
        }
    }

    private void act(Player player, BlockPosition position, KitBlockInteraction.Outcome outcome, String kitKey) {
        if (outcome == KitBlockInteraction.Outcome.OPEN_BLOCK_EDITOR) {
            menus.openBlockEditor(player, position);
            return;
        }
        Kit kit = kits.getKit(kitKey).orElse(null);
        if (kit == null) {
            return;
        }
        switch (outcome) {
            case PREVIEW -> menus.openPreview(player, kit);
            case CLAIM_OR_BUY -> claimOrBuy(player, kit);
            case REDEEM_KEY, NEED_KEY -> Lang.send(player, "General.Need Key");
            default -> {
            }
        }
    }

    /**
     * Design 7.5: a kit the player cannot claim but may buy goes through the buy flow, and the
     * cooldown is untouched until something is actually delivered.
     */
    private void claimOrBuy(Player player, Kit kit) {
        if (kit.isBuyable() && !player.hasPermission(Permissions.claim(kit))) {
            menus.openBuy(player, kit);
            return;
        }
        GiveResult result = giver.give(GiveRequest.claim(player, kit));
        giveMessages.send(player, kit, GiveSource.CLAIM, result);
    }

    /**
     * Keys arrive with the redemption service in task 7; until then a crate block always asks.
     */
    private boolean holdsKey(Player player) {
        return false;
    }

    private String displayNameOf(String kitKey) {
        return kits.getKit(kitKey).map(Kit::displayName).orElse(kitKey);
    }
}
