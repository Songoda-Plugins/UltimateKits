package com.songoda.ultimatekits.gui.admin;

import com.songoda.ultimatekits.api.kit.KitItem;
import com.songoda.ultimatekits.api.kit.RewardOptions;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * One admin's open kit editor. The item area is the truth: the kit is built from whatever is in
 * those slots, and those slots are what the admin gets back when the editor closes (design 6.1).
 */
public final class EditorSession {

    private final UUID adminId;
    private final String kitKey;
    private final List<KitItem> drawn = new ArrayList<>();
    private final List<KitItem> undrawn = new ArrayList<>();

    private boolean functionMode;
    private boolean reopening;
    private @Nullable Inventory grid;

    public EditorSession(UUID adminId, String kitKey) {
        this.adminId = adminId;
        this.kitKey = kitKey;
    }

    public UUID adminId() {
        return adminId;
    }

    public String kitKey() {
        return kitKey;
    }

    public boolean functionMode() {
        return functionMode;
    }

    public void toggleFunctionMode() {
        functionMode = !functionMode;
    }

    /**
     * Splits the kit into what the item area can show and what it cannot. The tail is remembered
     * rather than forgotten: a kit with more rewards than the grid has slots - which a legacy
     * import can easily produce - must not lose them to one visit to the editor.
     */
    public void layOut(List<KitItem> rewards) {
        int capacity = EditorLayout.itemSlots().length;
        drawn.clear();
        undrawn.clear();
        drawn.addAll(rewards.subList(0, Math.min(capacity, rewards.size())));
        if (rewards.size() > capacity) {
            undrawn.addAll(rewards.subList(capacity, rewards.size()));
        }
    }

    /**
     * The rewards the item area shows, in the order it shows them.
     */
    public List<KitItem> drawn() {
        return List.copyOf(drawn);
    }

    /**
     * Set while the plugin itself is taking the menu away to show another one, so the close is not
     * reported to the admin as the end of an editing session.
     */
    public void markReopening() {
        reopening = true;
    }

    public boolean reopening() {
        return reopening;
    }

    public void attach(Inventory grid) {
        this.grid = grid;
    }

    public Optional<Inventory> grid() {
        return Optional.ofNullable(grid);
    }

    /**
     * Whether this session is the one showing that inventory. A close event carries the inventory
     * that closed, which is the only thing that tells a stale menu from the one on screen.
     */
    public boolean isGrid(@Nullable Inventory inventory) {
        return grid != null && grid == inventory;
    }

    /**
     * Empties the item area and returns everything real that was in it. Markers are left out
     * because they stand for a command or a sum of money, not for an item the admin owns.
     */
    public List<ItemStack> takeItemsFromGrid(Inventory top, EditorItemLore markers) {
        List<ItemStack> taken = new ArrayList<>();
        for (int slot : EditorLayout.itemSlots()) {
            ItemStack stack = top.getItem(slot);
            top.setItem(slot, null);
            if (isReal(stack) && !markers.isMarker(stack)) {
                taken.add(stack);
            }
        }
        return taken;
    }

    /**
     * The item area read back as rewards. Each stack keeps the options of the reward it came from,
     * wherever the admin moved it to; a stack that matches nothing laid out is a new reward and
     * starts on the defaults.
     */
    public List<KitItem> toKitItems(Inventory top, EditorItemLore markers) {
        List<KitItem> unclaimed = new ArrayList<>(drawn);
        List<KitItem> result = new ArrayList<>();
        for (int slot : EditorLayout.itemSlots()) {
            ItemStack stack = top.getItem(slot);
            if (isReal(stack)) {
                KitItem payload = payload(stack, markers);
                result.add(withOptions(payload, claimOptions(unclaimed, payload)));
            }
        }
        result.addAll(undrawn);
        return result;
    }

    /**
     * Where a reward sits in a list, preferring the place it was last seen at; the admin may have
     * moved things around between a prompt being asked and the answer arriving.
     */
    static int indexOf(List<KitItem> rewards, int lastSeenAt, KitItem target) {
        if (lastSeenAt >= 0 && lastSeenAt < rewards.size()
                && isSameReward(rewards.get(lastSeenAt), target)) {
            return lastSeenAt;
        }
        for (int i = 0; i < rewards.size(); i++) {
            if (isSameReward(rewards.get(i), target)) {
                return i;
            }
        }
        return -1;
    }

    /**
     * Two identical stacks with different options cannot be told apart by anything the admin can
     * see either, so the first one laid out wins and is then used up.
     */
    private static RewardOptions claimOptions(List<KitItem> unclaimed, KitItem payload) {
        for (int i = 0; i < unclaimed.size(); i++) {
            if (isSameReward(unclaimed.get(i), payload)) {
                return unclaimed.remove(i).options();
            }
        }
        return RewardOptions.defaults();
    }

    static boolean isSameReward(KitItem laidOut, KitItem payload) {
        if (laidOut instanceof KitItem.CommandReward a && payload instanceof KitItem.CommandReward b) {
            return a.command().equals(b.command());
        }
        if (laidOut instanceof KitItem.MoneyReward a && payload instanceof KitItem.MoneyReward b) {
            return a.amount().compareTo(b.amount()) == 0;
        }
        if (laidOut instanceof KitItem.ItemReward a && payload instanceof KitItem.ItemReward b) {
            return a.item().isSimilar(b.item());
        }
        return false;
    }

    private static KitItem payload(ItemStack stack, EditorItemLore markers) {
        return markers.fromMarker(stack)
                .orElseGet(() -> new KitItem.ItemReward(stack.clone(), RewardOptions.defaults()));
    }

    static KitItem withOptions(KitItem reward, RewardOptions options) {
        if (reward instanceof KitItem.CommandReward command) {
            return new KitItem.CommandReward(command.command(), options);
        }
        if (reward instanceof KitItem.MoneyReward money) {
            return new KitItem.MoneyReward(money.amount(), options);
        }
        return new KitItem.ItemReward(((KitItem.ItemReward) reward).item(), options);
    }

    private static boolean isReal(@Nullable ItemStack stack) {
        return stack != null && !stack.getType().isAir();
    }
}
