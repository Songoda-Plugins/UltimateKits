package com.songoda.ultimatekits.reward;

import com.songoda.ultimatekits.Permissions;
import com.songoda.ultimatekits.api.cooldown.CooldownManager;
import com.songoda.ultimatekits.api.event.KitGivenEvent;
import com.songoda.ultimatekits.api.event.KitPreGiveEvent;
import com.songoda.ultimatekits.api.give.GiveRequest;
import com.songoda.ultimatekits.api.give.GiveResult;
import com.songoda.ultimatekits.api.give.GiveSource;
import com.songoda.ultimatekits.api.give.KitGiver;
import com.songoda.ultimatekits.api.kit.Kit;
import com.songoda.ultimatekits.api.kit.KitAnimation;
import com.songoda.ultimatekits.api.kit.KitItem;
import com.songoda.ultimatekits.config.GeneralSettingsView;
import com.songoda.ultimatekits.cooldown.CooldownRecorder;
import com.songoda.ultimatekits.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.plugin.PluginManager;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class KitGiverImpl implements KitGiver {

    private static final Logger LOGGER = Logger.getLogger(KitGiverImpl.class.getName());

    private final CooldownManager cooldowns;
    private final CooldownRecorder recorder;
    private final Economy economy;
    private final RewardSelector selector;
    private final RewardDeliverer deliverer;
    private final RewardPresenter presenter;
    private final PendingRewards pending;
    private final GeneralSettingsView settings;
    private final PluginManager pluginManager;

    public KitGiverImpl(CooldownManager cooldowns, CooldownRecorder recorder, Economy economy,
                        RewardSelector selector, RewardDeliverer deliverer, RewardPresenter presenter,
                        PendingRewards pending, GeneralSettingsView settings, PluginManager pluginManager) {
        this.cooldowns = cooldowns;
        this.recorder = recorder;
        this.economy = economy;
        this.selector = selector;
        this.deliverer = deliverer;
        this.presenter = presenter;
        this.pending = pending;
        this.settings = settings;
        this.pluginManager = pluginManager;
    }

    @Override
    public GiveResult give(GiveRequest request) {
        Optional<GiveResult.Reason> refusal = checkPreconditions(request);
        if (refusal.isPresent()) {
            return new GiveResult.Refused(refusal.get());
        }
        List<KitItem> rewards = selectRewards(request);
        if (!hasInventorySpace(request, rewards)) {
            return new GiveResult.Refused(GiveResult.Reason.NO_SPACE);
        }
        if (isCancelled(request)) {
            return new GiveResult.Refused(GiveResult.Reason.CANCELLED);
        }
        return commit(request, rewards);
    }

    private Optional<GiveResult.Reason> checkPreconditions(GiveRequest request) {
        if (!hasPermission(request)) {
            return Optional.of(GiveResult.Reason.NO_PERMISSION);
        }
        if (request.kit().items().isEmpty()) {
            return Optional.of(GiveResult.Reason.NO_REWARDS);
        }
        Optional<GiveResult.Reason> waiting = checkCooldown(request);
        return waiting.isPresent() ? waiting : checkPurchase(request);
    }

    private boolean hasPermission(GiveRequest request) {
        return request.ignorePermission() || request.player().hasPermission(permissionNode(request));
    }

    private static String permissionNode(GiveRequest request) {
        return request.source() == GiveSource.PURCHASE
                ? Permissions.buy(request.kit())
                : Permissions.claim(request.kit());
    }

    /**
     * A player whose claims are still being read is refused: answering from an empty cache would
     * hand out a kit that is really on cooldown, which relogging would then repeat at will.
     */
    private Optional<GiveResult.Reason> checkCooldown(GiveRequest request) {
        Kit kit = request.kit();
        if (request.ignoreCooldown() || !(kit.isSingleUse() || kit.delaySeconds() > 0)) {
            return Optional.empty();
        }
        UUID playerId = request.player().getUniqueId();
        if (cooldowns.isLoading(playerId)) {
            return Optional.of(GiveResult.Reason.NOT_READY);
        }
        if (kit.isSingleUse()) {
            return cooldowns.hasClaimed(playerId, kit)
                    ? Optional.of(GiveResult.Reason.ALREADY_CLAIMED)
                    : Optional.empty();
        }
        return cooldowns.getRemaining(playerId, kit)
                .filter(remaining -> !remaining.isZero() && !remaining.isNegative())
                .map(remaining -> GiveResult.Reason.COOLDOWN);
    }

    private Optional<GiveResult.Reason> checkPurchase(GiveRequest request) {
        if (request.source() != GiveSource.PURCHASE) {
            return Optional.empty();
        }
        Optional<BigDecimal> price = request.kit().salePrice();
        if (price.isEmpty()) {
            return Optional.of(GiveResult.Reason.NOT_FOR_SALE);
        }
        if (!economy.isAvailable()) {
            return Optional.of(GiveResult.Reason.NO_ECONOMY);
        }
        if (economy.balance(request.player()).compareTo(price.get()) < 0) {
            return Optional.of(GiveResult.Reason.INSUFFICIENT_FUNDS);
        }
        return Optional.empty();
    }

    private List<KitItem> selectRewards(GiveRequest request) {
        Kit kit = request.kit();
        if (kit.animation() != KitAnimation.ROULETTE) {
            return selector.select(kit, request.itemLimit(), request.multiplier());
        }
        List<KitItem> spins = new ArrayList<>();
        for (int spin = 0; spin < request.multiplier(); spin++) {
            spins.add(selector.spin(kit));
        }
        return List.copyOf(spins);
    }

    private boolean hasInventorySpace(GiveRequest request, List<KitItem> rewards) {
        if (request.ignoreInventorySpace() || !settings.requireInventorySpace()) {
            return true;
        }
        PlayerInventory inventory = request.player().getInventory();
        if (request.kit().animation() == KitAnimation.ROULETTE) {
            return InventorySpace.freeSlots(inventory) >= request.multiplier();
        }
        return InventorySpace.fits(inventory, rewards);
    }

    private boolean isCancelled(GiveRequest request) {
        KitPreGiveEvent event = new KitPreGiveEvent(request.player(), request.kit(), request.source());
        pluginManager.callEvent(event);
        return event.isCancelled();
    }

    private GiveResult commit(GiveRequest request, List<KitItem> rewards) {
        Optional<BigDecimal> price = priceToPay(request);
        if (price.isPresent() && !economy.withdraw(request.player(), price.get())) {
            return new GiveResult.Refused(withdrawalRefusal());
        }
        recordClaim(request);
        handOut(request, rewards, price);
        pluginManager.callEvent(new KitGivenEvent(request.player(), request.kit(), request.source(), rewards));
        return new GiveResult.Given(rewards);
    }

    // A kit without a delay has nothing to remember: a row per player per free kit would be read
    // back on every join and never answer a question. A give that skipped the cooldown check is
    // not the player's claim, so it must not start their wait either.
    private void recordClaim(GiveRequest request) {
        if (request.ignoreCooldown() || request.kit().delaySeconds() == 0) {
            return;
        }
        recorder.record(request.player().getUniqueId(), request.kit(), Instant.now());
    }

    private static Optional<BigDecimal> priceToPay(GiveRequest request) {
        return request.source() == GiveSource.PURCHASE ? request.kit().salePrice() : Optional.empty();
    }

    private GiveResult.Reason withdrawalRefusal() {
        return economy.isAvailable() ? GiveResult.Reason.INSUFFICIENT_FUNDS : GiveResult.Reason.NO_ECONOMY;
    }

    private void handOut(GiveRequest request, List<KitItem> rewards, Optional<BigDecimal> price) {
        if (request.kit().animation() != KitAnimation.ROULETTE) {
            deliverNow(request, rewards, price);
            return;
        }
        present(request, rewards, registerPending(request, rewards, price));
    }

    private void deliverNow(GiveRequest request, List<KitItem> rewards, Optional<BigDecimal> price) {
        try {
            deliverer.deliver(request.player(), request.kit().key(), rewards);
        } catch (RuntimeException e) {
            price.ifPresent(amount -> refund(request, amount));
            throw e;
        }
    }

    private PendingReward registerPending(GiveRequest request, List<KitItem> rewards, Optional<BigDecimal> price) {
        try {
            return pending.add(request.player().getUniqueId(), request.kit(), request.source(), rewards);
        } catch (RuntimeException e) {
            price.ifPresent(amount -> refund(request, amount));
            throw e;
        }
    }

    // The reward is already owed once it is pending, so a broken animation is logged, never refunded.
    private void present(GiveRequest request, List<KitItem> rewards, PendingReward owed) {
        Player player = request.player();
        try {
            presenter.present(player, request.kit(), rewards, delivery(player.getUniqueId(), owed.id()));
        } catch (RuntimeException e) {
            LOGGER.log(Level.SEVERE, e, () -> "Kit " + request.kit().key()
                    + ": the reward animation failed to start; reward " + owed.id() + " stays pending for "
                    + player.getName());
        }
    }

    /**
     * Resolves the player when the animation ends rather than holding on to him for its duration;
     * a player who left in the meantime keeps the reward pending for his next join.
     */
    private Runnable delivery(UUID playerId, UUID owedId) {
        return () -> {
            Player recipient = Bukkit.getPlayer(playerId);
            if (recipient != null) {
                pending.deliver(recipient, owedId);
            }
        };
    }

    private void refund(GiveRequest request, BigDecimal amount) {
        economy.deposit(request.player(), amount);
        LOGGER.severe(() -> "Kit " + request.kit().key() + ": delivery failed after payment of "
                + amount.toPlainString() + "; refunded to " + request.player().getName());
    }
}
