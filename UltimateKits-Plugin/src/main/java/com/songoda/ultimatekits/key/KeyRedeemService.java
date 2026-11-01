package com.songoda.ultimatekits.key;

import com.songoda.ultimatekits.api.give.GiveRequest;
import com.songoda.ultimatekits.api.give.GiveResult;
import com.songoda.ultimatekits.api.give.GiveSource;
import com.songoda.ultimatekits.api.give.KitGiver;
import com.songoda.ultimatekits.api.key.KeyDefinition;
import com.songoda.ultimatekits.api.kit.Kit;
import com.songoda.ultimatekits.reward.HandSlot;
import net.vortexdevelopment.vinject.annotation.component.Component;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.Optional;
import java.util.logging.Logger;

/**
 * Turns a key in a player's hand into a kit. Design 6.2 fixes the order: read the tag, run the
 * give pipeline, and take the key only once the pipeline says the reward is owed. The pipeline
 * delivers a plain kit before it returns and registers a roulette kit's reward as pending before
 * it returns, so the key leaves the hand in the same tick the reward became the player's.
 */
@Component
public final class KeyRedeemService {

    private static final Logger LOGGER = Logger.getLogger(KeyRedeemService.class.getName());

    public enum Outcome {
        REDEEMED,
        WRONG_KIT,
        NOT_A_KEY,
        UNKNOWN_TYPE,
        SLOT_CHANGED,
        REFUSED
    }

    public record Result(Outcome outcome, Optional<GiveResult> give) {

        static Result of(Outcome outcome) {
            return new Result(outcome, Optional.empty());
        }
    }

    private final KeyItems keys;
    private final KeysConfig definitions;
    private final KitGiver giver;

    public KeyRedeemService(KeyItems keys, KeysConfig definitions, KitGiver giver) {
        this.keys = keys;
        this.definitions = definitions;
        this.giver = giver;
    }

    public Result redeem(Player player, Kit kit, EquipmentSlot hand) {
        ItemStack held = player.getInventory().getItem(hand);
        Optional<KeyTag> tag = keys.read(held);
        if (tag.isEmpty()) {
            return Result.of(Outcome.NOT_A_KEY);
        }
        if (!tag.get().opens(kit.key())) {
            return Result.of(Outcome.WRONG_KIT);
        }
        Optional<KeyDefinition> definition = definitions.get(tag.get().definitionName());
        if (definition.isEmpty()) {
            LOGGER.warning(() -> "Key of " + player.getName() + " names the key type "
                    + tag.get().definitionName() + ", which is not in keys.yml; refusing to redeem it");
            return Result.of(Outcome.UNKNOWN_TYPE);
        }
        return give(player, kit, hand, held.clone(), definition.get());
    }

    private Result give(Player player, Kit kit, EquipmentSlot hand, ItemStack key, KeyDefinition definition) {
        GiveResult give = giver.give(request(player, kit, definition));
        if (!(give instanceof GiveResult.Given)) {
            return new Result(Outcome.REFUSED, Optional.of(give));
        }
        if (!HandSlot.consumeOne(player, hand, key)) {
            LOGGER.severe(() -> "Kit " + kit.key() + " was given to " + player.getName()
                    + " but the key had left the hand slot before it could be taken");
            return new Result(Outcome.SLOT_CHANGED, Optional.of(give));
        }
        return new Result(Outcome.REDEEMED, Optional.of(give));
    }

    /**
     * Spec 6.2: a key carries no permission - holding it is the permission - and it bypasses the
     * cooldown, because the player already paid for the kit when he got the key.
     */
    private static GiveRequest request(Player player, Kit kit, KeyDefinition definition) {
        return new GiveRequest(player, kit, GiveSource.KEY, definition.itemCount(kit.key()),
                definition.kitMultiplier(), true, false, true);
    }
}
