package com.songoda.ultimatekits.command;

import com.songoda.core.vortexcore.command.annotation.BaseCommand;
import com.songoda.core.vortexcore.command.annotation.Command;
import com.songoda.core.vortexcore.command.annotation.Param;
import com.songoda.core.vortexcore.command.annotation.Sender;
import com.songoda.core.vortexcore.command.annotation.SubCommand;
import com.songoda.core.vortexcore.command.annotation.TabComplete;
import com.songoda.core.vortexcore.text.lang.Lang;
import com.songoda.ultimatekits.api.kit.Kit;
import com.songoda.ultimatekits.api.kit.KitManager;
import com.songoda.ultimatekits.gui.Menus;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;

@Command(value = "previewkit", aliases = {"pk", "preview"})
public final class PreviewKitCommand {

    private final KitManager kits;
    private final Menus menus;

    public PreviewKitCommand(KitManager kits, Menus menus) {
        this.kits = kits;
        this.menus = menus;
    }

    @BaseCommand
    public void usage(@Sender CommandSender sender) {
        Lang.send(sender, "Commands.Preview Usage");
    }

    @SubCommand("{kit}")
    public void preview(@Sender CommandSender sender, @Param("kit") Kit kit) {
        if (!(sender instanceof Player player)) {
            Lang.send(sender, "Commands.Players Only");
            return;
        }
        if (kit == null) {
            Lang.send(sender, "Commands.No Such Kit");
            return;
        }
        if (!mayPreview(player, kit)) {
            Lang.send(sender, "Commands.No Permission");
            return;
        }
        menus.openPreview(player, kit);
    }

    @TabComplete(command = "", argIndex = 0)
    public List<String> completeKit(CommandSender sender) {
        if (sender instanceof Player player && !player.hasPermission(Permissions.ADMIN)) {
            return Completions.kitKeys(kits.getVisibleKits(player));
        }
        return Completions.kitKeys(kits.getKits());
    }

    private boolean mayPreview(Player player, Kit kit) {
        return player.hasPermission(Permissions.ADMIN) || kits.getVisibleKits(player).contains(kit);
    }
}
