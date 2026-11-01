package com.songoda.ultimatekits.command;

import com.songoda.core.command.annotation.BaseCommand;
import com.songoda.core.command.annotation.Command;
import com.songoda.core.command.annotation.Param;
import com.songoda.core.command.annotation.Permission;
import com.songoda.core.command.annotation.Sender;
import com.songoda.core.command.annotation.SubCommand;
import com.songoda.core.command.annotation.TabComplete;
import com.songoda.core.text.MiniMessagePlaceholder;
import com.songoda.core.text.lang.Lang;
import com.songoda.ultimatekits.Permissions;
import com.songoda.ultimatekits.Regions;
import com.songoda.ultimatekits.api.give.GiveRequest;
import com.songoda.ultimatekits.api.give.GiveResult;
import com.songoda.ultimatekits.api.give.GiveSource;
import com.songoda.ultimatekits.api.give.KitGiver;
import com.songoda.ultimatekits.api.kit.Kit;
import com.songoda.ultimatekits.api.kit.KitManager;
import com.songoda.ultimatekits.gui.Menus;
import com.songoda.ultimatekits.reward.GiveMessages;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

@Command(value = "kit", aliases = {"kits"})
public final class KitCommand {

    private final Plugin plugin;
    private final KitManager kits;
    private final KitGiver giver;
    private final GiveMessages messages;
    private final Menus menus;

    public KitCommand(Plugin plugin, KitManager kits, KitGiver giver, GiveMessages messages, Menus menus) {
        this.plugin = plugin;
        this.kits = kits;
        this.giver = giver;
        this.messages = messages;
        this.menus = menus;
    }

    @BaseCommand
    public void usage(@Sender CommandSender sender) {
        if (sender instanceof Player player) {
            menus.openKits(player);
            return;
        }
        Lang.send(sender, "Commands.Kit Usage");
    }

    @SubCommand("{kit}")
    public void claim(@Sender CommandSender sender, @Param("kit") Kit kit) {
        if (!(sender instanceof Player player)) {
            Lang.send(sender, "Commands.Players Only");
            return;
        }
        if (kit == null) {
            Lang.send(sender, "Commands.No Such Kit");
            return;
        }
        menus.claimOrBuy(player, kit);
    }

    /**
     * One message to the sender however many players were given the kit: the legacy plugin sent
     * one per recipient, which made {@code /kit <kit> all} unusable on a busy server. A forced
     * give can still be refused — a full inventory is the common one — so the summary counts the
     * gives that happened, not the players that were asked.
     */
    @SubCommand("{kit} {target}")
    @Permission(value = Permissions.ADMIN, message = "lang:Commands.No Permission")
    public void giveTo(@Sender CommandSender sender, @Param("kit") Kit kit, @Param("target") String target) {
        if (!sender.hasPermission(Permissions.ADMIN)) {
            Lang.send(sender, "Commands.No Permission");
            return;
        }
        if (kit == null) {
            Lang.send(sender, "Commands.No Such Kit");
            return;
        }
        Optional<Collection<Player>> recipients = TargetPlayers.resolveOrReport(sender, target);
        if (recipients.isEmpty()) {
            return;
        }
        Collection<Player> players = recipients.get();
        giveAll(kit, players).thenAccept(given -> notifySender(sender,
                () -> confirm(sender, kit, target, players, given)));
    }

    @TabComplete(command = "", argIndex = 0)
    public List<String> completeKit(CommandSender sender) {
        return Completions.kitKeysFor(sender, kits);
    }

    @TabComplete(command = "{kit}", argIndex = 1)
    public List<String> completeTarget(CommandSender sender) {
        return sender.hasPermission(Permissions.ADMIN) ? Completions.playersAndAll() : List.of();
    }

    /**
     * Each recipient is given the kit on their own thread, so on Folia the count is known only once
     * every one of them has had their turn.
     */
    private CompletableFuture<Integer> giveAll(Kit kit, Collection<Player> recipients) {
        List<CompletableFuture<Boolean>> gives = recipients.stream()
                .map(recipient -> Regions.supply(plugin, recipient, () -> give(kit, recipient), false))
                .toList();
        return CompletableFuture.allOf(gives.toArray(CompletableFuture[]::new))
                .thenApply(done -> (int) gives.stream().filter(CompletableFuture::join).count());
    }

    private boolean give(Kit kit, Player recipient) {
        GiveResult result = giver.give(GiveRequest.forced(recipient, kit, GiveSource.COMMAND));
        messages.send(recipient, kit, GiveSource.COMMAND, result);
        return result instanceof GiveResult.Given;
    }

    private void notifySender(CommandSender sender, Runnable confirmation) {
        if (sender instanceof Player player) {
            Regions.run(plugin, player, confirmation);
        } else {
            confirmation.run();
        }
    }

    private void confirm(CommandSender sender, Kit kit, String target, Collection<Player> recipients, int given) {
        MiniMessagePlaceholder kitName = new MiniMessagePlaceholder("kit", kit.displayName());
        if (TargetPlayers.ALL.equalsIgnoreCase(target)) {
            confirmAll(sender, kitName, recipients.size(), given);
            return;
        }
        MiniMessagePlaceholder name = new MiniMessagePlaceholder("player", recipients.iterator().next().getName());
        Lang.send(sender, given == 1 ? "Commands.Kit Given" : "Commands.Kit Not Given", kitName, name);
    }

    private void confirmAll(CommandSender sender, MiniMessagePlaceholder kitName, int asked, int given) {
        if (given == asked) {
            Lang.send(sender, "Commands.Kit Given All", kitName, new MiniMessagePlaceholder("amount", given));
            return;
        }
        Lang.send(sender, "Commands.Kit Given Some", kitName,
                new MiniMessagePlaceholder("amount", given), new MiniMessagePlaceholder("value", asked));
    }
}
