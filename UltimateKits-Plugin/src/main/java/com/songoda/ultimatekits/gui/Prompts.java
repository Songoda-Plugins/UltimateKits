package com.songoda.ultimatekits.gui;

import com.songoda.core.vortexcore.spi.ChatPrompts;
import com.songoda.core.vortexcore.text.MiniMessagePlaceholder;
import com.songoda.core.vortexcore.text.lang.Lang;
import net.vortexdevelopment.vinject.annotation.component.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * Asks a player a question in chat. The core hands the answer to a one-shot consumer and, when the
 * player leaves, calls that consumer with {@code null}; this turns both of those into the two
 * outcomes a menu cares about and drops answers that belong to a prompt nobody is waiting for any
 * more (design 6.5).
 */
@Component
public final class Prompts {

    private static final MiniMessagePlaceholder[] NO_PLACEHOLDERS = new MiniMessagePlaceholder[0];

    private final Map<UUID, Long> pending = new ConcurrentHashMap<>();

    public void ask(Player player, String langKey, BiConsumer<Player, String> onAnswer, Consumer<Player> onCancel) {
        ask(player, langKey, NO_PLACEHOLDERS, onAnswer, onCancel);
    }

    public void ask(Player player, String langKey, MiniMessagePlaceholder placeholder,
                    BiConsumer<Player, String> onAnswer, Consumer<Player> onCancel) {
        ask(player, langKey, new MiniMessagePlaceholder[]{placeholder}, onAnswer, onCancel);
    }

    private void ask(Player player, String langKey, MiniMessagePlaceholder[] placeholders,
                     BiConsumer<Player, String> onAnswer, Consumer<Player> onCancel) {
        UUID playerId = player.getUniqueId();
        long token = pending.merge(playerId, 1L, Long::sum);
        Lang.send(player, langKey, placeholders);
        Lang.send(player, "Prompts.Cancel Hint", new MiniMessagePlaceholder("value", cancelWord()));
        ChatPrompts.promptPlayer(player, answer -> deliver(playerId, token, answer, onAnswer, onCancel));
    }

    /**
     * Spec 5.7: an answer that is not a number is reported and treated as a cancellation, so the
     * menu comes back instead of the admin being left in chat.
     */
    public void askNumber(Player player, String langKey, BiConsumer<Player, BigDecimal> onAnswer,
                          Consumer<Player> onCancel) {
        ask(player, langKey, (answering, answer) -> {
            BigDecimal number = parse(answer);
            if (number == null) {
                Lang.send(answering, "Commands.Not A Number", new MiniMessagePlaceholder("value", answer));
                onCancel.accept(answering);
                return;
            }
            onAnswer.accept(answering, number);
        }, onCancel);
    }

    public void cancel(UUID playerId) {
        pending.remove(playerId);
    }

    private void deliver(UUID playerId, long token, @Nullable String answer,
                         BiConsumer<Player, String> onAnswer, Consumer<Player> onCancel) {
        if (!pending.remove(playerId, token) || answer == null) {
            return;
        }
        Player player = Bukkit.getPlayer(playerId);
        if (player == null) {
            return;
        }
        if (answer.trim().equalsIgnoreCase(cancelWord())) {
            onCancel.accept(player);
            return;
        }
        onAnswer.accept(player, answer.trim());
    }

    private static @Nullable BigDecimal parse(String answer) {
        try {
            return new BigDecimal(answer.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String cancelWord() {
        return Lang.getString("Prompts.Cancel Word");
    }
}
