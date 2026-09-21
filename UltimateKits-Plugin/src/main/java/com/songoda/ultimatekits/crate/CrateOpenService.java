package com.songoda.ultimatekits.crate;

import com.songoda.ultimatekits.api.give.GiveRequest;
import com.songoda.ultimatekits.api.give.GiveResult;
import com.songoda.ultimatekits.api.give.GiveSource;
import com.songoda.ultimatekits.api.give.KitGiver;
import com.songoda.ultimatekits.api.key.CrateDefinition;
import com.songoda.ultimatekits.api.kit.Kit;
import com.songoda.ultimatekits.reward.HandSlot;
import com.songoda.ultimatekits.api.kit.KitManager;
import net.vortexdevelopment.vinject.annotation.component.Component;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.Optional;
import java.util.logging.Logger;

/**
 * Opens a crate a player is holding. The order is the one design 6.2 lays down for keys: read the
 * tag, run the give pipeline, take the crate only once the pipeline says the reward is owed.
 * Design 7 row 3: the crate's own item count and multiplier are used, which the legacy plugin
 * silently ignored.
 */
@Component
public final class CrateOpenService {

    private static final Logger LOGGER = Logger.getLogger(CrateOpenService.class.getName());

    public enum Outcome {
        OPENED,
        UNKNOWN_KIT,
        NOT_A_CRATE,
        UNKNOWN_TYPE,
        SLOT_CHANGED,
        REFUSED
    }

    public record Result(Outcome outcome, Optional<Kit> kit, Optional<GiveResult> give) {

        static Result of(Outcome outcome) {
            return new Result(outcome, Optional.empty(), Optional.empty());
        }
    }

    private final CrateItems crates;
    private final CratesConfig definitions;
    private final KitManager kits;
    private final KitGiver giver;

    public CrateOpenService(CrateItems crates, CratesConfig definitions, KitManager kits, KitGiver giver) {
        this.crates = crates;
        this.definitions = definitions;
        this.kits = kits;
        this.giver = giver;
    }

    public Result open(Player player, EquipmentSlot hand) {
        ItemStack held = player.getInventory().getItem(hand);
        Optional<CrateTag> tag = crates.read(held);
        if (tag.isEmpty()) {
            return Result.of(Outcome.NOT_A_CRATE);
        }
        Optional<Kit> kit = kits.getKit(tag.get().kitKey());
        if (kit.isEmpty()) {
            return new Result(Outcome.UNKNOWN_KIT, Optional.empty(), Optional.empty());
        }
        Optional<CrateDefinition> definition = definitions.get(tag.get().definitionName());
        if (definition.isEmpty()) {
            LOGGER.warning(() -> "Crate of " + player.getName() + " names the crate type "
                    + tag.get().definitionName() + ", which is not in crates.yml; refusing to open it");
            return Result.of(Outcome.UNKNOWN_TYPE);
        }
        return give(player, kit.get(), hand, held.clone(), definition.get());
    }

    private Result give(Player player, Kit kit, EquipmentSlot hand, ItemStack crate, CrateDefinition definition) {
        GiveResult give = giver.give(request(player, kit, definition));
        if (!(give instanceof GiveResult.Given)) {
            return new Result(Outcome.REFUSED, Optional.of(kit), Optional.of(give));
        }
        if (!HandSlot.consumeOne(player, hand, crate)) {
            LOGGER.severe(() -> "Kit " + kit.key() + " was given to " + player.getName()
                    + " but the crate had left the hand slot before it could be taken");
            return new Result(Outcome.SLOT_CHANGED, Optional.of(kit), Optional.of(give));
        }
        return new Result(Outcome.OPENED, Optional.of(kit), Optional.of(give));
    }

    private static GiveRequest request(Player player, Kit kit, CrateDefinition definition) {
        return new GiveRequest(player, kit, GiveSource.CRATE, definition.itemCount(),
                definition.kitMultiplier(), true, false, true);
    }
}
