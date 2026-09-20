package com.songoda.ultimatekits.gui.player;

/**
 * When the roulette strip moves and where it stops. The winner is decided and already owed
 * before the animation starts (design 6.2), so the timeline is pure arithmetic: it picks a
 * number of steps that is congruent to the winner's index and slows down towards it.
 */
public final class RouletteTimeline {

    private static final int BASE_STEPS = 40;
    private static final int SLOW_STEPS = 10;

    private final int itemCount;
    private final int[] stepTicks;

    public RouletteTimeline(int itemCount, int winnerIndex, double durationMultiplier) {
        if (itemCount < 1) {
            throw new IllegalArgumentException("a roulette needs at least one item, got " + itemCount);
        }
        if (winnerIndex < 0 || winnerIndex >= itemCount) {
            throw new IllegalArgumentException("winner " + winnerIndex + " is outside 0.." + (itemCount - 1));
        }
        this.itemCount = itemCount;
        this.stepTicks = stepTicks(stepsFor(itemCount, winnerIndex), scale(durationMultiplier));
    }

    public int totalTicks() {
        return stepTicks[stepTicks.length - 1];
    }

    /**
     * The index of the item sitting in the centre slot at the given tick.
     */
    public int offsetAt(int tick) {
        return stepsUntil(tick) % itemCount;
    }

    public boolean isTickSound(int tick) {
        int steps = stepsUntil(tick);
        return steps > 0 && stepTicks[steps - 1] == tick;
    }

    public boolean finished(int tick) {
        return tick >= totalTicks();
    }

    private int stepsUntil(int tick) {
        int steps = 0;
        while (steps < stepTicks.length && stepTicks[steps] <= tick) {
            steps++;
        }
        return steps;
    }

    /**
     * The strip starts centred on item 0, so a run of {@code steps} that is congruent to the
     * winner's index modulo the strip length always ends on the winner.
     */
    private static int stepsFor(int itemCount, int winnerIndex) {
        return BASE_STEPS + Math.floorMod(winnerIndex - BASE_STEPS, itemCount);
    }

    private static int[] stepTicks(int steps, double multiplier) {
        int[] ticks = new int[steps];
        int slowFrom = steps - SLOW_STEPS;
        long elapsed = 0;
        for (int step = 0; step < steps; step++) {
            elapsed += 1 + Math.max(0, step - slowFrom + 1);
            ticks[step] = (int) Math.max(step + 1, Math.round(elapsed * multiplier));
        }
        return ticks;
    }

    private static double scale(double durationMultiplier) {
        return durationMultiplier > 0 ? durationMultiplier : 1.0;
    }
}
