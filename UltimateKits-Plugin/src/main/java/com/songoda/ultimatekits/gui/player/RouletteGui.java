package com.songoda.ultimatekits.gui.player;

import com.songoda.core.vortexcore.compatibility.folia.SchedulerTask;
import com.songoda.core.vortexcore.compatibility.folia.SchedulerUtils;
import com.songoda.core.vortexcore.gui.Gui;
import com.songoda.core.vortexcore.text.MiniMessagePlaceholder;
import com.songoda.core.vortexcore.text.lang.Lang;
import com.songoda.ultimatekits.api.kit.Kit;
import com.songoda.ultimatekits.gui.GuiStyle;
import com.songoda.ultimatekits.gui.MenuContext;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.UUID;

/**
 * Shows a reward the player is already owed. The winner was picked and written to the pending
 * rewards before this menu opened (design 6.2), so the animation decides nothing: it scrolls to
 * the winner and then runs what it was handed: the next spin, or the delivery. If it is
 * destroyed instead, the pending reward is paid out on quit, on the next join or at shutdown.
 */
public final class RouletteGui {

    private static final int ROWS = 3;
    private static final int COLUMNS = 9;
    private static final int CENTRE_COLUMN = 4;
    private static final int STRIP_ROW = 1;
    private static final int CLOSE_DELAY_TICKS = 50;

    private final MenuContext context;
    private final Kit kit;
    private final List<ItemStack> strip;
    private final RouletteTimeline timeline;
    private final Runnable onFinished;
    private final UUID viewerId;
    private final Gui gui;

    private SchedulerTask task;
    private int tick;
    private boolean finished;

    public RouletteGui(MenuContext context, Kit kit, List<ItemStack> strip, int winnerIndex,
                       double durationMultiplier, Player viewer, Runnable onFinished) {
        this.context = context;
        this.kit = kit;
        this.strip = List.copyOf(strip);
        this.timeline = new RouletteTimeline(strip.size(), winnerIndex, durationMultiplier);
        this.onFinished = onFinished;
        this.viewerId = viewer.getUniqueId();
        this.gui = new Gui(context.title("Gui.Roulette.Title",
                new MiniMessagePlaceholder("kit", kit.displayName())), ROWS);
    }

    public void show(Player viewer) {
        gui.setCancelClick(true);
        draw();
        gui.setOnClose(event -> onClose());
        task = SchedulerUtils.runTaskTimer(context.plugin(), this::tick, 1, 1);
        gui.show(viewer);
    }

    private void tick() {
        if (finished) {
            return;
        }
        Player viewer = Bukkit.getPlayer(viewerId);
        if (viewer == null) {
            stop();
            return;
        }
        tick++;
        draw();
        if (timeline.isTickSound(tick)) {
            viewer.playSound(viewer, Sound.UI_BUTTON_CLICK, 1.0f, 1.0f);
        }
        if (timeline.finished(tick)) {
            finish(viewer);
        }
    }

    private void finish(Player viewer) {
        finished = true;
        stop();
        viewer.playSound(viewer, Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.0f);
        Lang.send(viewer, "General.Roulette Won",
                new MiniMessagePlaceholder("value", context.itemText().nameOf(centreItem())));
        onFinished.run();
        SchedulerUtils.runTaskLater(context.plugin(), gui::closeAll, CLOSE_DELAY_TICKS);
    }

    /**
     * The player cannot walk out of a spin that is still running; the server can, and then the
     * pending reward pays instead.
     */
    private void onClose() {
        if (finished || !context.plugin().isEnabled()) {
            stop();
            return;
        }
        SchedulerUtils.runTaskLater(context.plugin(), this::reopen, 1);
    }

    private void reopen() {
        Player viewer = Bukkit.getPlayer(viewerId);
        if (finished || viewer == null) {
            stop();
            return;
        }
        gui.show(viewer);
    }

    private void stop() {
        GuiStyle.cancel(task);
        task = null;
    }

    private void draw() {
        int offset = timeline.offsetAt(tick);
        for (int column = 0; column < COLUMNS; column++) {
            gui.addItem(strip.get(Math.floorMod(offset + column - CENTRE_COLUMN, strip.size())), column, STRIP_ROW);
            gui.addItem(column == CENTRE_COLUMN ? pointer() : context.style().randomGlassPane(), column, 0);
            gui.addItem(column == CENTRE_COLUMN ? pointer() : context.style().randomGlassPane(), column, ROWS - 1);
        }
    }

    private ItemStack centreItem() {
        return strip.get(timeline.offsetAt(tick));
    }

    private ItemStack pointer() {
        return context.style().blank(Material.TRIPWIRE_HOOK);
    }
}
