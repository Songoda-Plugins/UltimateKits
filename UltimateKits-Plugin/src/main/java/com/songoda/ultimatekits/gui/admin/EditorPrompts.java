package com.songoda.ultimatekits.gui.admin;

import com.songoda.core.vortexcore.text.MiniMessagePlaceholder;
import com.songoda.core.vortexcore.text.lang.Lang;
import com.songoda.ultimatekits.gui.Prompts;
import com.songoda.ultimatekits.kit.KitDefinition;
import com.songoda.ultimatekits.kit.KitManagerImpl;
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

    void ask(Player admin, String promptKey, BiConsumer<Player, String> onAnswer, Consumer<Player> onCancel) {
        closeQuietly(admin);
        prompts.ask(admin, promptKey, later(onAnswer), later(onCancel));
    }

    void ask(Player admin, String promptKey, MiniMessagePlaceholder placeholder,
             BiConsumer<Player, String> onAnswer, Consumer<Player> onCancel) {
        closeQuietly(admin);
        prompts.ask(admin, promptKey, placeholder, later(onAnswer), later(onCancel));
    }

    void askNumber(Player admin, String promptKey, BiConsumer<Player, BigDecimal> onAnswer,
                   Consumer<Player> onCancel) {
        closeQuietly(admin);
        prompts.askNumber(admin, promptKey, later(onAnswer), later(onCancel));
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
    private <T> BiConsumer<Player, T> later(BiConsumer<Player, T> action) {
        return (player, answer) -> {
            closeQuietly(player);
            action.accept(player, answer);
        };
    }

    private Consumer<Player> later(Consumer<Player> action) {
        return player -> {
            closeQuietly(player);
            action.accept(player);
        };
    }
}
