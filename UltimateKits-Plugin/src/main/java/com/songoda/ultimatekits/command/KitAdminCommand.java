package com.songoda.ultimatekits.command;

import com.songoda.core.vortexcore.command.annotation.BaseCommand;
import com.songoda.core.vortexcore.command.annotation.Command;
import com.songoda.core.vortexcore.command.annotation.Param;
import com.songoda.core.vortexcore.command.annotation.Sender;
import com.songoda.core.vortexcore.command.annotation.SubCommand;
import com.songoda.core.vortexcore.command.annotation.TabArgs;
import com.songoda.core.vortexcore.command.annotation.TabComplete;
import com.songoda.core.vortexcore.text.MiniMessagePlaceholder;
import com.songoda.core.vortexcore.text.lang.Lang;
import com.songoda.ultimatekits.UltimateKits;
import com.songoda.ultimatekits.api.block.BlockPosition;
import com.songoda.ultimatekits.api.block.KitBlock;
import com.songoda.ultimatekits.api.key.CrateDefinition;
import com.songoda.ultimatekits.api.key.KeyDefinition;
import com.songoda.ultimatekits.api.kit.Kit;
import com.songoda.ultimatekits.block.KitBlockManagerImpl;
import com.songoda.ultimatekits.crate.CrateItems;
import com.songoda.ultimatekits.crate.CratesConfig;
import com.songoda.ultimatekits.key.KeyItems;
import com.songoda.ultimatekits.key.KeysConfig;
import com.songoda.ultimatekits.kit.KitCreationException;
import com.songoda.ultimatekits.kit.KitManagerImpl;
import com.songoda.ultimatekits.gui.Menus;
import com.songoda.ultimatekits.kit.KitNames;
import org.bukkit.block.Block;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;

@Command(value = "kitadmin", aliases = {"kp", "uk", "ultimatekits"})
public final class KitAdminCommand {

    private static final int REACH = 200;

    private final UltimateKits plugin;
    private final KitManagerImpl kits;
    private final KitBlockManagerImpl kitBlocks;
    private final Menus menus;
    private final KeysConfig keyDefinitions;
    private final CratesConfig crateDefinitions;
    private final KeyItems keyItems;
    private final CrateItems crateItems;

    public KitAdminCommand(UltimateKits plugin, KitManagerImpl kits, KitBlockManagerImpl kitBlocks, Menus menus,
                           KeysConfig keyDefinitions, CratesConfig crateDefinitions,
                           KeyItems keyItems, CrateItems crateItems) {
        this.plugin = plugin;
        this.kits = kits;
        this.kitBlocks = kitBlocks;
        this.menus = menus;
        this.keyDefinitions = keyDefinitions;
        this.crateDefinitions = crateDefinitions;
        this.keyItems = keyItems;
        this.crateItems = crateItems;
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
            if (sender instanceof Player admin) {
                menus.openKitEditor(admin, kit);
            }
        } catch (KitCreationException e) {
            Lang.send(sender, e.messageKey(), new MiniMessagePlaceholder("value", name));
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

    /**
     * The editor for a kit the admin names, rather than for the block in front of them.
     */
    @SubCommand("edit {kit}")
    public void editKit(@Sender CommandSender sender, @Param("kit") Kit kit) {
        if (!mayAdminister(sender)) {
            return;
        }
        if (!(sender instanceof Player admin)) {
            Lang.send(sender, "Commands.Players Only");
            return;
        }
        if (kit == null) {
            Lang.send(sender, "Commands.No Such Kit");
            return;
        }
        menus.openKitEditor(admin, kit);
    }

    @SubCommand("categories")
    public void categories(@Sender CommandSender sender) {
        if (!mayAdminister(sender)) {
            return;
        }
        if (!(sender instanceof Player admin)) {
            Lang.send(sender, "Commands.Players Only");
            return;
        }
        menus.openCategoryEditor(admin);
    }

    @SubCommand("remove")
    public void remove(@Sender CommandSender sender) {
        if (!mayAdminister(sender)) {
            return;
        }
        targetedBlock(sender).ifPresent(block -> unbind(sender, block));
    }

    @SubCommand("key")
    public void keyUsage(@Sender CommandSender sender) {
        if (mayAdminister(sender)) {
            Lang.send(sender, "Commands.Key Usage");
        }
    }

    /**
     * Legacy argument order (spec 6.1): the kit comes first for keys and last-but-one for crates.
     * It reads wrong, and every admin who has used the plugin types it that way.
     */
    @SubCommand("key {kit} {key} {target} {amount=1}")
    public void key(@Sender CommandSender sender, @Param("kit") String kitName, @Param("key") String keyName,
                    @Param("target") String target, @Param("amount") String amount) {
        if (!mayAdminister(sender)) {
            return;
        }
        Optional<Kit> kit = kits.getKit(kitName);
        if (kit.isEmpty() && !TargetPlayers.ALL.equalsIgnoreCase(kitName)) {
            Lang.send(sender, "Commands.Unknown Kit", new MiniMessagePlaceholder("kit", kitName));
            return;
        }
        Optional<KeyDefinition> definition = keyDefinitions.get(keyName);
        if (definition.isEmpty()) {
            Lang.send(sender, "Commands.Unknown Key", new MiniMessagePlaceholder("value", keyName));
            return;
        }
        OptionalInt stack = amountOf(sender, amount);
        Optional<Collection<Player>> recipients = stack.isEmpty() ? Optional.empty() : recipientsOf(sender, target);
        if (recipients.isEmpty()) {
            return;
        }
        for (Player recipient : recipients.get()) {
            handOut(recipient, keyItems.create(kit, definition.get(), stack.getAsInt()));
            announceKey(recipient, kit);
        }
        confirm(sender, target, recipients.get(), stack.getAsInt(), definition.get().name(),
                "Commands.Key Given", "Commands.Key Given All");
    }

    @SubCommand("crate")
    public void crateUsage(@Sender CommandSender sender) {
        if (mayAdminister(sender)) {
            Lang.send(sender, "Commands.Crate Usage");
        }
    }

    @SubCommand("crate {target} {kit} {crate} {amount=1}")
    public void crate(@Sender CommandSender sender, @Param("target") String target, @Param("kit") String kitName,
                      @Param("crate") String crateName, @Param("amount") String amount) {
        if (!mayAdminister(sender)) {
            return;
        }
        Optional<Kit> kit = kits.getKit(kitName);
        if (kit.isEmpty()) {
            Lang.send(sender, "Commands.Unknown Kit", new MiniMessagePlaceholder("kit", kitName));
            return;
        }
        Optional<CrateDefinition> definition = crateDefinitions.get(crateName);
        if (definition.isEmpty()) {
            Lang.send(sender, "Commands.Unknown Crate", new MiniMessagePlaceholder("value", crateName));
            return;
        }
        OptionalInt stack = amountOf(sender, amount);
        Optional<Collection<Player>> recipients = stack.isEmpty() ? Optional.empty() : recipientsOf(sender, target);
        if (recipients.isEmpty()) {
            return;
        }
        for (Player recipient : recipients.get()) {
            handOut(recipient, crateItems.create(kit.get(), definition.get(), stack.getAsInt()));
            Lang.send(recipient, "General.Crate Received",
                    new MiniMessagePlaceholder("kit", kit.get().displayName()),
                    new MiniMessagePlaceholder("value", definition.get().name()));
        }
        confirm(sender, target, recipients.get(), stack.getAsInt(), definition.get().name(),
                "Commands.Crate Given", "Commands.Crate Given All");
    }

    @TabComplete(command = "", argIndex = 0)
    public List<String> completeSubCommand(CommandSender sender) {
        return sender.hasPermission(Permissions.ADMIN)
                ? List.of("reload", "createkit", "set", "edit", "categories", "remove", "key", "crate")
                : List.of();
    }

    /**
     * The core runs a pattern completer for every position after its last placeholder, so each of
     * these checks the argument it was actually asked about; without that, the kit names would be
     * suggested again where the key name belongs.
     */
    @TabComplete(command = "key {kit}", argIndex = 1)
    public List<String> completeKeyKit(CommandSender sender, @TabArgs String[] args) {
        return at(sender, args, 1) ? withAll(Completions.kitKeys(kits.getKits())) : List.of();
    }

    @TabComplete(command = "key {kit} {key}", argIndex = 2)
    public List<String> completeKeyName(CommandSender sender, @TabArgs String[] args) {
        return at(sender, args, 2) ? keyDefinitions.all().stream().map(KeyDefinition::name).toList() : List.of();
    }

    @TabComplete(command = "key {kit} {key} {target}", argIndex = 3)
    public List<String> completeKeyTarget(CommandSender sender, @TabArgs String[] args) {
        return at(sender, args, 3) ? Completions.playersAndAll() : List.of();
    }

    @TabComplete(command = "crate {target}", argIndex = 1)
    public List<String> completeCrateTarget(CommandSender sender, @TabArgs String[] args) {
        return at(sender, args, 1) ? Completions.playersAndAll() : List.of();
    }

    @TabComplete(command = "crate {target} {kit}", argIndex = 2)
    public List<String> completeCrateKit(CommandSender sender, @TabArgs String[] args) {
        return at(sender, args, 2) ? Completions.kitKeys(kits.getKits()) : List.of();
    }

    @TabComplete(command = "crate {target} {kit} {crate}", argIndex = 3)
    public List<String> completeCrateName(CommandSender sender, @TabArgs String[] args) {
        return at(sender, args, 3) ? crateDefinitions.all().stream().map(CrateDefinition::name).toList() : List.of();
    }

    @TabComplete(command = "set {kit}", argIndex = 1)
    public List<String> completeKit(CommandSender sender) {
        return sender.hasPermission(Permissions.ADMIN) ? Completions.kitKeys(kits.getKits()) : List.of();
    }

    @TabComplete(command = "edit {kit}", argIndex = 1)
    public List<String> completeEditKit(CommandSender sender) {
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

    private static boolean at(CommandSender sender, String[] args, int argument) {
        return sender.hasPermission(Permissions.ADMIN) && args.length == argument + 1;
    }

    private static List<String> withAll(List<String> values) {
        List<String> suggestions = new ArrayList<>(values);
        suggestions.add(TargetPlayers.ALL);
        return suggestions;
    }

    private OptionalInt amountOf(CommandSender sender, String argument) {
        int amount;
        try {
            amount = Integer.parseInt(argument);
        } catch (NumberFormatException e) {
            Lang.send(sender, "Commands.Not A Number", new MiniMessagePlaceholder("value", argument));
            return OptionalInt.empty();
        }
        if (amount < 1) {
            Lang.send(sender, "Commands.Not A Positive Number", new MiniMessagePlaceholder("value", argument));
            return OptionalInt.empty();
        }
        return OptionalInt.of(amount);
    }

    private Optional<Collection<Player>> recipientsOf(CommandSender sender, String target) {
        Optional<Collection<Player>> recipients = TargetPlayers.resolve(target);
        if (recipients.isEmpty()) {
            Lang.send(sender, "Commands.Unknown Player", new MiniMessagePlaceholder("player", target));
        }
        return recipients;
    }

    /**
     * A wildcard key has no kit to name, and "a Any kit key" is not a sentence.
     */
    private static void announceKey(Player recipient, Optional<Kit> kit) {
        kit.ifPresentOrElse(
                bound -> Lang.send(recipient, "General.Key Received",
                        new MiniMessagePlaceholder("kit", bound.displayName())),
                () -> Lang.send(recipient, "General.Any Key Received"));
    }

    private static void handOut(Player player, ItemStack item) {
        Map<Integer, ItemStack> overflow = player.getInventory().addItem(item);
        for (ItemStack left : overflow.values()) {
            player.getWorld().dropItem(player.getLocation(), left);
        }
    }

    /**
     * Design 7 row 8 again: one message to the sender, whether he named a player or everyone.
     */
    private static void confirm(CommandSender sender, String target, Collection<Player> recipients,
                                int amount, String type, String oneKey, String allKey) {
        MiniMessagePlaceholder stack = new MiniMessagePlaceholder("amount", amount);
        MiniMessagePlaceholder named = new MiniMessagePlaceholder("value", type);
        if (TargetPlayers.ALL.equalsIgnoreCase(target)) {
            Lang.send(sender, allKey, stack, named, new MiniMessagePlaceholder("count", recipients.size()));
            return;
        }
        Lang.send(sender, oneKey, stack, named,
                new MiniMessagePlaceholder("player", recipients.iterator().next().getName()));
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
}
