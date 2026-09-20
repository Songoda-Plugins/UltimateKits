package com.songoda.ultimatekits.command;

import com.songoda.core.vortexcore.command.annotation.BaseCommand;
import com.songoda.core.vortexcore.command.annotation.Command;
import com.songoda.core.vortexcore.command.annotation.Param;
import com.songoda.core.vortexcore.command.annotation.Sender;
import com.songoda.core.vortexcore.command.annotation.SubCommand;
import com.songoda.core.vortexcore.command.annotation.TabComplete;
import com.songoda.core.vortexcore.text.MiniMessagePlaceholder;
import com.songoda.core.vortexcore.text.lang.Lang;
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

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Command(value = "kit", aliases = {"kits"})
public final class KitCommand {

    private final KitManager kits;
    private final KitGiver giver;
    private final GiveMessages messages;
    private final Menus menus;

    public KitCommand(KitManager kits, KitGiver giver, GiveMessages messages, Menus menus) {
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
        GiveResult result = giver.give(GiveRequest.claim(player, kit));
        messages.send(player, kit, GiveSource.CLAIM, result);
    }

    /**
     * One message to the sender however many players were given the kit: the legacy plugin sent
     * one per recipient, which made {@code /kit <kit> all} unusable on a busy server. A forced
     * give can still be refused — a full inventory is the common one — so the summary counts the
     * gives that happened, not the players that were asked.
     */
    @SubCommand("{kit} {target}")
    public void giveTo(@Sender CommandSender sender, @Param("kit") Kit kit, @Param("target") String target) {
        if (!sender.hasPermission(Permissions.ADMIN)) {
            Lang.send(sender, "Commands.No Permission");
            return;
        }
        if (kit == null) {
            Lang.send(sender, "Commands.No Such Kit");
            return;
        }
        Optional<Collection<Player>> recipients = TargetPlayers.resolve(target);
        if (recipients.isEmpty()) {
            Lang.send(sender, "Commands.Unknown Player", new MiniMessagePlaceholder("player", target));
            return;
        }
        confirm(sender, kit, target, recipients.get(), giveAll(kit, recipients.get()));
    }

    @TabComplete(command = "", argIndex = 0)
    public List<String> completeKit(CommandSender sender) {
        if (sender instanceof Player player && !player.hasPermission(Permissions.ADMIN)) {
            return Completions.kitKeys(kits.getVisibleKits(player));
        }
        return Completions.kitKeys(kits.getKits());
    }

    @TabComplete(command = "{kit}", argIndex = 1)
    public List<String> completeTarget(CommandSender sender) {
        return sender.hasPermission(Permissions.ADMIN) ? Completions.playersAndAll() : List.of();
    }

    private int giveAll(Kit kit, Collection<Player> recipients) {
        int given = 0;
        for (Player recipient : recipients) {
            GiveResult result = giver.give(GiveRequest.forced(recipient, kit, GiveSource.COMMAND));
            messages.send(recipient, kit, GiveSource.COMMAND, result);
            if (result instanceof GiveResult.Given) {
                given++;
            }
        }
        return given;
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
