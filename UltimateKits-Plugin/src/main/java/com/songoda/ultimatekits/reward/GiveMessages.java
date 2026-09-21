package com.songoda.ultimatekits.reward;

import com.songoda.core.vortexcore.text.MiniMessagePlaceholder;
import com.songoda.core.vortexcore.text.lang.Lang;
import com.songoda.core.vortexcore.utils.TimeUtils;
import com.songoda.ultimatekits.api.cooldown.CooldownManager;
import com.songoda.ultimatekits.api.give.GiveResult;
import com.songoda.ultimatekits.api.give.GiveSource;
import com.songoda.ultimatekits.api.kit.Kit;
import com.songoda.ultimatekits.api.kit.KitAnimation;
import com.songoda.ultimatekits.config.GeneralSettingsView;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

public final class GiveMessages {

    private final CooldownManager cooldowns;
    private final GeneralSettingsView settings;

    public GiveMessages(CooldownManager cooldowns, GeneralSettingsView settings) {
        this.cooldowns = cooldowns;
        this.settings = settings;
    }

    private static String keyFor(GiveSource source, GiveResult result) {
        if (result instanceof GiveResult.Refused refused) {
            return refusalKey(refused.reason());
        }
        return successKey(source);
    }

    private static String successKey(GiveSource source) {
        return switch (source) {
            case PURCHASE -> "General.Kit Purchased";
            case KEY -> "General.Key Redeemed";
            case CRATE -> "General.Crate Opened";
            case CLAIM, COMMAND, STARTER -> "General.Kit Received";
        };
    }

    private static String refusalKey(GiveResult.Reason reason) {
        return switch (reason) {
            case NO_PERMISSION -> "General.No Permission";
            case COOLDOWN -> "General.Cooldown";
            case ALREADY_CLAIMED -> "General.Single Use";
            case NO_SPACE -> "General.Inventory Full";
            case NO_ECONOMY -> "General.No Economy";
            case INSUFFICIENT_FUNDS -> "General.Cannot Afford";
            case CANCELLED -> "General.Give Cancelled";
            case NOT_FOR_SALE -> "General.Not For Sale";
            case NOT_READY -> "General.Not Ready";
            case NO_REWARDS -> "General.No Rewards";
        };
    }

    public void send(Player player, Kit kit, GiveSource source, GiveResult result) {
        Lang.send(player, keyFor(source, result), placeholdersFor(player, kit, result));
        if (result instanceof GiveResult.Given && shouldPlaySound(kit)) {
            player.playSound(player, Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.0f);
        }
    }

    /**
     * A roulette kit plays the same sound itself when the spin lands on the reward, which is the
     * moment the player is actually given anything.
     */
    private boolean shouldPlaySound(Kit kit) {
        return settings.playClaimSound() && kit.animation() != KitAnimation.ROULETTE;
    }

    private MiniMessagePlaceholder[] placeholdersFor(Player player, Kit kit, GiveResult result) {
        MiniMessagePlaceholder kitName = new MiniMessagePlaceholder("kit", kit.displayName());
        if (!isCooldown(result)) {
            return new MiniMessagePlaceholder[]{kitName};
        }
        return new MiniMessagePlaceholder[]{kitName, new MiniMessagePlaceholder("time", remainingTime(player, kit))};
    }

    private static boolean isCooldown(GiveResult result) {
        return result instanceof GiveResult.Refused refused && refused.reason() == GiveResult.Reason.COOLDOWN;
    }

    private String remainingTime(Player player, Kit kit) {
        long seconds = cooldowns.getRemaining(player.getUniqueId(), kit)
                .map(remaining -> Math.max(0, remaining.toSeconds()))
                .orElse(0L);
        return TimeUtils.secondsToTime(seconds);
    }
}
