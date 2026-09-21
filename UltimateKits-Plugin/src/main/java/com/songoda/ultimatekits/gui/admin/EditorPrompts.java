package com.songoda.ultimatekits.gui.admin;

import com.songoda.core.vortexcore.text.MiniMessagePlaceholder;
import com.songoda.core.vortexcore.text.lang.Lang;
import com.songoda.ultimatekits.gui.Prompts;
import com.songoda.ultimatekits.kit.KitDefinition;
import com.songoda.ultimatekits.kit.KitManagerImpl;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.math.BigDecimal;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * How the editor talks to the admin outside its own grid: closing a menu it is about to replace,
 * asking a question in chat, and reporting a kit that is no longer there. The editor and its
 * option menus share this, so every one of them closes and reopens the same way.
 */
final class EditorPrompts {

    private final KitManagerImpl kits;
    private final Prompts prompts;
    private final EditorSessions sessions;

    EditorPrompts(KitManagerImpl kits, Prompts prompts, EditorSessions sessions) {
        this.kits = kits;
        this.prompts = prompts;
        this.sessions = sessions;
    }

    void cancel(UUID playerId) {
        prompts.cancel(playerId);
    }

    /**
     * A prompt outlives the tick it was asked in, so only the admin's id is kept and the player is
     * looked up again when the answer arrives (design 6.5).
     */
    void ask(Player admin, String promptKey, BiConsumer<Player, String> onAnswer, Consumer<Player> onCancel) {
        UUID adminId = admin.getUniqueId();
        closeQuietly(admin);
        prompts.ask(admin, promptKey, answer -> later(adminId, player -> onAnswer.accept(player, answer)),
                () -> later(adminId, onCancel));
    }

    void ask(Player admin, String promptKey, MiniMessagePlaceholder placeholder,
             BiConsumer<Player, String> onAnswer, Consumer<Player> onCancel) {
        UUID adminId = admin.getUniqueId();
        closeQuietly(admin);
        prompts.ask(admin, promptKey, placeholder,
                answer -> later(adminId, player -> onAnswer.accept(player, answer)),
                () -> later(adminId, onCancel));
    }

    void askNumber(Player admin, String promptKey, BiConsumer<Player, BigDecimal> onAnswer,
                   Consumer<Player> onCancel) {
        UUID adminId = admin.getUniqueId();
        closeQuietly(admin);
        prompts.askNumber(admin, promptKey, amount -> later(adminId, player -> onAnswer.accept(player, amount)),
                () -> later(adminId, onCancel));
    }

    /**
     * Closes a menu the plugin is about to replace. The session still saves and hands its items
     * back; it just does not tell the admin they finished editing, because they did not.
     */
    void closeQuietly(Player admin) {
        sessions.get(admin.getUniqueId()).ifPresent(EditorSession::markReopening);
        admin.closeInventory();
    }

    /**
     * The kit a menu is about to draw, or nothing and a word to the admin when it went away while
     * they were looking at it.
     */
    @Nullable KitDefinition definition(Player admin, String kitKey) {
        KitDefinition kit = kits.getDefinition(kitKey).orElse(null);
        if (kit == null) {
            closeQuietly(admin);
            Lang.send(admin, "Commands.Unknown Kit", new MiniMessagePlaceholder("kit", kitKey));
        }
        return kit;
    }

    /**
     * An answer arrives with the admin's screen already cleared: anything they opened while typing
     * saves and hands its items back first, so what the answer adds is not overwritten a moment
     * later by a menu that was drawn before it.
     */
    private void later(UUID adminId, Consumer<Player> action) {
        Player player = Bukkit.getPlayer(adminId);
        if (player == null) {
            return;
        }
        closeQuietly(player);
        action.accept(player);
    }
}
