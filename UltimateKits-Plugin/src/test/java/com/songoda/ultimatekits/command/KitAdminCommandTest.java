package com.songoda.ultimatekits.command;

import com.songoda.core.vortexcore.text.MiniMessagePlaceholder;
import com.songoda.core.vortexcore.text.lang.Lang;
import com.songoda.ultimatekits.UltimateKits;
import com.songoda.ultimatekits.api.block.BlockPosition;
import com.songoda.ultimatekits.api.block.KitBlock;
import com.songoda.ultimatekits.api.block.KitBlockManager;
import com.songoda.ultimatekits.block.KitBlockManagerImpl;
import com.songoda.ultimatekits.category.CategoryManager;
import com.songoda.ultimatekits.config.GeneralSettingsView;
import com.songoda.ultimatekits.gui.Menus;
import com.songoda.ultimatekits.kit.KitDefinition;
import com.songoda.ultimatekits.kit.KitDirectory;
import com.songoda.ultimatekits.kit.KitManagerImpl;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockito.MockedStatic;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class KitAdminCommandTest {

    private static final BlockPosition POSITION = new BlockPosition("world", 1, 2, 3);

    private final UltimateKits plugin = mock(UltimateKits.class);
    private final KitBlockManagerImpl kitBlocks = mock(KitBlockManagerImpl.class);
    private final KitDirectory directory = mock(KitDirectory.class);
    private final Menus menus = mock(Menus.class);
    private final List<KitDefinition> stored = new ArrayList<>();

    private KitManagerImpl kits;
    private KitAdminCommand command;
    private MockedStatic<Lang> lang;

    @BeforeEach
    void setUp() {
        MockBukkit.mock();
        lang = mockStatic(Lang.class);
        when(directory.load()).thenReturn(stored);
        CategoryManager categories = mock(CategoryManager.class);
        when(categories.get(anyString())).thenReturn(Optional.empty());
        KitBlockManager blocks = mock(KitBlockManager.class);
        when(blocks.getBlocks(anyString())).thenReturn(List.of());
        kits = new KitManagerImpl(directory, categories, blocks, mock(GeneralSettingsView.class));
        command = new KitAdminCommand(plugin, kits, kitBlocks, menus);
    }

    @AfterEach
    void tearDown() {
        lang.close();
        MockBukkit.unmock();
    }

    @Test
    void everySubCommandRefusesASenderWithoutTheAdminPermission() {
        CommandSender sender = mock(CommandSender.class);

        command.usage(sender);
        command.reload(sender);
        command.createKit(sender, "tools");
        command.set(sender, kit("tools"));
        command.edit(sender);
        command.remove(sender);

        verify(plugin, never()).runReloadHooks();
        verifyNoInteractions(kitBlocks);
        verifyNoInteractions(menus);
        assertThat(kits.getKits()).isEmpty();
        lang.verify(() -> Lang.send(sender, "Commands.No Permission"), org.mockito.Mockito.times(6));
    }

    @Test
    void reloadRunsTheHooksAndSaysThatKitFilesNeedARestart() {
        CommandSender admin = admin();

        command.reload(admin);

        verify(plugin).runReloadHooks();
        lang.verify(() -> Lang.send(admin, "Commands.Reloaded"));
        lang.verify(() -> Lang.send(admin, "Commands.Reload Kits Hint"));
    }

    @Test
    void createKitNormalisesTheNameBeforeCreatingIt() {
        CommandSender admin = admin();

        command.createKit(admin, "Smoke_Test");

        assertThat(kits.getKits()).extracting(kit -> kit.key()).containsExactly("smoke_test");
        lang.verify(() -> Lang.send(eq(admin), eq("Commands.Kit Created"), any(MiniMessagePlaceholder.class)));
    }

    @Test
    void anInvalidNameAnExistingKitAndAnUnreadableFileAreToldApart() {
        CommandSender admin = admin();
        stored.add(new KitDefinition("tools"));
        kits = new KitManagerImpl(directory, mock(CategoryManager.class), mock(KitBlockManager.class),
                mock(GeneralSettingsView.class));
        when(directory.exists("blocked")).thenReturn(true);
        command = new KitAdminCommand(plugin, kits, kitBlocks, menus);

        command.createKit(admin, "not a valid !!! name");
        command.createKit(admin, "tools");
        command.createKit(admin, "blocked");

        lang.verify(() -> Lang.send(eq(admin), eq("Commands.Invalid Kit Name"), any(MiniMessagePlaceholder.class)));
        lang.verify(() -> Lang.send(eq(admin), eq("Commands.Kit Exists"), any(MiniMessagePlaceholder.class)));
        lang.verify(() -> Lang.send(eq(admin), eq("Commands.Kit File Exists"), any(MiniMessagePlaceholder.class)));
    }

    @Test
    void setBindsTheTargetedBlockToTheKit() {
        Player admin = adminLookingAt(block());

        command.set(admin, kit("tools"));

        verify(kitBlocks).bind(POSITION, "tools");
        lang.verify(() -> Lang.send(eq(admin), eq("Commands.Block Bound"),
                any(MiniMessagePlaceholder.class), any(MiniMessagePlaceholder.class)));
    }

    @Test
    void setRefusesAKitThatCouldNotBeResolved() {
        Player admin = adminLookingAt(block());

        command.set(admin, null);

        verify(kitBlocks, never()).bind(any(), anyString());
        lang.verify(() -> Lang.send(admin, "Commands.No Such Kit"));
    }

    @Test
    void theConsoleCannotBindOrUnbindABlock() {
        CommandSender admin = admin();

        command.set(admin, kit("tools"));
        command.remove(admin);

        verifyNoInteractions(kitBlocks);
        lang.verify(() -> Lang.send(admin, "Commands.Players Only"), org.mockito.Mockito.times(2));
    }

    @Test
    void lookingAtNothingIsItsOwnAnswer() {
        Player admin = adminLookingAt(null);

        command.remove(admin);

        verify(kitBlocks, never()).unbind(any());
        lang.verify(() -> Lang.send(admin, "Commands.No Kit Block In Sight"));
    }

    @Test
    void removeUnbindsABoundBlockAndNamesTheKitItHeld() {
        Player admin = adminLookingAt(block());
        KitBlock bound = mock(KitBlock.class);
        when(bound.kitKey()).thenReturn("tools");
        when(kitBlocks.getBlock(POSITION)).thenReturn(Optional.of(bound));

        command.remove(admin);

        verify(kitBlocks).unbind(POSITION);
        lang.verify(() -> Lang.send(eq(admin), eq("Commands.Block Unbound"),
                any(MiniMessagePlaceholder.class), any(MiniMessagePlaceholder.class)));
    }

    @Test
    void editOpensTheBlockEditorForTheTargetedKitBlock() {
        Player admin = adminLookingAt(block());
        when(kitBlocks.getBlock(POSITION)).thenReturn(Optional.of(mock(KitBlock.class)));

        command.edit(admin);

        verify(menus).openBlockEditor(admin, POSITION);
    }

    @Test
    void editSaysSoWhenTheTargetedBlockIsNotBound() {
        Player admin = adminLookingAt(block());
        when(kitBlocks.getBlock(POSITION)).thenReturn(Optional.empty());

        command.edit(admin);

        verifyNoInteractions(menus);
        lang.verify(() -> Lang.send(admin, "Commands.Not A Kit Block"));
    }

    @Test
    void removeLeavesABlockThatIsNotBoundAlone() {
        Player admin = adminLookingAt(block());
        when(kitBlocks.getBlock(POSITION)).thenReturn(Optional.empty());

        command.remove(admin);

        verify(kitBlocks, never()).unbind(any());
        lang.verify(() -> Lang.send(admin, "Commands.Not A Kit Block"));
    }

    private static KitDefinition kit(String key) {
        return new KitDefinition(key);
    }

    private static CommandSender admin() {
        CommandSender admin = mock(CommandSender.class);
        when(admin.hasPermission(Permissions.ADMIN)).thenReturn(true);
        return admin;
    }

    private static Player adminLookingAt(Block target) {
        Player admin = mock(Player.class);
        when(admin.hasPermission(Permissions.ADMIN)).thenReturn(true);
        when(admin.getTargetBlockExact(200)).thenReturn(target);
        return admin;
    }

    private static Block block() {
        World world = mock(World.class);
        when(world.getName()).thenReturn(POSITION.worldName());
        Block block = mock(Block.class);
        when(block.getWorld()).thenReturn(world);
        when(block.getX()).thenReturn(POSITION.x());
        when(block.getY()).thenReturn(POSITION.y());
        when(block.getZ()).thenReturn(POSITION.z());
        when(block.getType()).thenReturn(Material.CHEST);
        return block;
    }
}
