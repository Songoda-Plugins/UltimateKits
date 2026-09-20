package com.songoda.ultimatekits.command;

import com.songoda.core.vortexcore.command.annotation.BaseCommand;
import com.songoda.core.vortexcore.command.annotation.Command;
import com.songoda.core.vortexcore.command.annotation.Param;
import com.songoda.core.vortexcore.command.annotation.Sender;
import com.songoda.core.vortexcore.command.annotation.SubCommand;
import com.songoda.core.vortexcore.command.annotation.TabComplete;
import com.songoda.core.vortexcore.text.MiniMessagePlaceholder;
import com.songoda.core.vortexcore.text.lang.Lang;
import com.songoda.ultimatekits.UltimateKits;
import com.songoda.ultimatekits.api.block.BlockPosition;
import com.songoda.ultimatekits.api.block.KitBlock;
import com.songoda.ultimatekits.api.kit.Kit;
import com.songoda.ultimatekits.block.KitBlockManagerImpl;
import com.songoda.ultimatekits.kit.KitCreationException;
import com.songoda.ultimatekits.kit.KitManagerImpl;
import com.songoda.ultimatekits.gui.Menus;
import com.songoda.ultimatekits.kit.KitNames;
import org.bukkit.block.Block;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Optional;

@Command(value = "kitadmin", aliases = {"kp", "uk", "ultimatekits"})
public final class KitAdminCommand {

    private static final int REACH = 200;

    private final UltimateKits plugin;
    private final KitManagerImpl kits;
    private final KitBlockManagerImpl kitBlocks;
    private final Menus menus;

    public KitAdminCommand(UltimateKits plugin, KitManagerImpl kits, KitBlockManagerImpl kitBlocks, Menus menus) {
        this.plugin = plugin;
        this.kits = kits;
        this.kitBlocks = kitBlocks;
        this.menus = menus;
    }

    @BaseCommand
    public void usage(@Sender CommandSender sender) {
        if (mayAdminister(sender)) {
            Lang.send(sender, "Commands.Kit Admin Usage");
        }
    }

    /**
     * Kit files are not reloaded: the core caches a YAML directory batch for the life of the
     * server, so the admin is told instead of being left with stale kits and a success message.
     */
    @SubCommand("reload")
    public void reload(@Sender CommandSender sender) {
        if (!mayAdminister(sender)) {
            return;
        }
        plugin.runReloadHooks();
        Lang.send(sender, "Commands.Reloaded");
        Lang.send(sender, "Commands.Reload Kits Hint");
    }

    @SubCommand("createkit {name}")
    public void createKit(@Sender CommandSender sender, @Param("name") String name) {
        if (!mayAdminister(sender)) {
            return;
        }
        try {
            Kit kit = kits.createKit(KitNames.normalizeKey(name));
            Lang.send(sender, "Commands.Kit Created", new MiniMessagePlaceholder("kit", kit.displayName()));
        } catch (KitCreationException e) {
            Lang.send(sender, creationFailureKey(e), new MiniMessagePlaceholder("value", name));
        }
    }

    @SubCommand("set {kit}")
    public void set(@Sender CommandSender sender, @Param("kit") Kit kit) {
        if (!mayAdminister(sender)) {
            return;
        }
        if (kit == null) {
            Lang.send(sender, "Commands.No Such Kit");
            return;
        }
        targetedBlock(sender).ifPresent(block -> {
            kitBlocks.bind(BlockPosition.of(block), kit.key());
            Lang.send(sender, "Commands.Block Bound",
                    new MiniMessagePlaceholder("kit", kit.displayName()),
                    new MiniMessagePlaceholder("value", Lang.translateBlockName(block.getType())));
        });
    }

    /**
     * Same entry point as sneak + right click, for the admin who is standing too far away.
     */
    @SubCommand("edit")
    public void edit(@Sender CommandSender sender) {
        if (!mayAdminister(sender)) {
            return;
        }
        targetedBlock(sender).ifPresent(block -> openBlockEditor(sender, block));
    }

    @SubCommand("remove")
    public void remove(@Sender CommandSender sender) {
        if (!mayAdminister(sender)) {
            return;
        }
        targetedBlock(sender).ifPresent(block -> unbind(sender, block));
    }

    @TabComplete(command = "", argIndex = 0)
    public List<String> completeSubCommand(CommandSender sender) {
        return sender.hasPermission(Permissions.ADMIN)
                ? List.of("reload", "createkit", "set", "edit", "remove")
                : List.of();
    }

    @TabComplete(command = "set {kit}", argIndex = 1)
    public List<String> completeKit(CommandSender sender) {
        return sender.hasPermission(Permissions.ADMIN) ? Completions.kitKeys(kits.getKits()) : List.of();
    }

    private void openBlockEditor(CommandSender sender, Block block) {
        BlockPosition position = BlockPosition.of(block);
        if (kitBlocks.getBlock(position).isEmpty()) {
            Lang.send(sender, "Commands.Not A Kit Block");
            return;
        }
        menus.openBlockEditor((Player) sender, position);
    }

    private void unbind(CommandSender sender, Block block) {
        BlockPosition position = BlockPosition.of(block);
        Optional<KitBlock> bound = kitBlocks.getBlock(position);
        if (bound.isEmpty()) {
            Lang.send(sender, "Commands.Not A Kit Block");
            return;
        }
        String kitKey = bound.get().kitKey();
        kitBlocks.unbind(position);
        Lang.send(sender, "Commands.Block Unbound",
                new MiniMessagePlaceholder("kit", displayNameOf(kitKey)),
                new MiniMessagePlaceholder("value", Lang.translateBlockName(block.getType())));
    }

    private Optional<Block> targetedBlock(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            Lang.send(sender, "Commands.Players Only");
            return Optional.empty();
        }
        Block block = player.getTargetBlockExact(REACH);
        if (block == null) {
            Lang.send(sender, "Commands.No Kit Block In Sight");
            return Optional.empty();
        }
        return Optional.of(block);
    }

    private boolean mayAdminister(CommandSender sender) {
        if (sender.hasPermission(Permissions.ADMIN)) {
            return true;
        }
        Lang.send(sender, "Commands.No Permission");
        return false;
    }

    private String displayNameOf(String kitKey) {
        return kits.getKit(kitKey).map(Kit::displayName).orElse(kitKey);
    }

    private static String creationFailureKey(KitCreationException failure) {
        return switch (failure.reason()) {
            case INVALID_KEY -> "Commands.Invalid Kit Name";
            case KIT_EXISTS -> "Commands.Kit Exists";
            case FILE_EXISTS -> "Commands.Kit File Exists";
        };
    }
}
