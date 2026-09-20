package com.songoda.ultimatekits.gui.player;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

class RouletteTimelineTest {

    @Test
    void theStripStopsOnTheWinner() {
        for (int winner = 0; winner < 7; winner++) {
            RouletteTimeline timeline = new RouletteTimeline(7, winner, 1.0);

            assertThat(timeline.offsetAt(timeline.totalTicks())).isEqualTo(winner);
        }
    }

    @Test
    void theWinnerStaysCentredAfterTheLastTick() {
        RouletteTimeline timeline = new RouletteTimeline(5, 3, 1.0);

        assertThat(timeline.finished(timeline.totalTicks())).isTrue();
        assertThat(timeline.finished(timeline.totalTicks() - 1)).isFalse();
        assertThat(timeline.offsetAt(timeline.totalTicks() + 100)).isEqualTo(3);
    }

    @Test
    void theMultiplierScalesTheDuration() {
        RouletteTimeline normal = new RouletteTimeline(6, 2, 1.0);
        RouletteTimeline slow = new RouletteTimeline(6, 2, 2.0);

        assertThat(slow.totalTicks()).isCloseTo(normal.totalTicks() * 2, org.assertj.core.data.Offset.offset(1));
        assertThat(slow.offsetAt(slow.totalTicks())).isEqualTo(2);
    }

    @Test
    void theStripOnlyEverSlowsDown() {
        RouletteTimeline timeline = new RouletteTimeline(9, 4, 1.0);

        int previousTick = 0;
        int previousGap = 0;
        for (int tick = 1; tick <= timeline.totalTicks(); tick++) {
            if (!timeline.isTickSound(tick)) {
                continue;
            }
            int gap = tick - previousTick;
            assertThat(gap).isGreaterThanOrEqualTo(previousGap);
            previousGap = gap;
            previousTick = tick;
        }
        assertThat(previousTick).isEqualTo(timeline.totalTicks());
    }

    @Test
    void theStripAdvancesOneItemPerSoundedTick() {
        RouletteTimeline timeline = new RouletteTimeline(4, 1, 1.0);

        int offset = timeline.offsetAt(0);
        for (int tick = 1; tick <= timeline.totalTicks(); tick++) {
            int next = timeline.offsetAt(tick);
            assertThat(next).isEqualTo(timeline.isTickSound(tick) ? (offset + 1) % 4 : offset);
            offset = next;
        }
    }

    @Test
    void aWinnerOutsideTheStripIsRejected() {
        assertThatIllegalArgumentException().isThrownBy(() -> new RouletteTimeline(3, 3, 1.0));
        assertThatIllegalArgumentException().isThrownBy(() -> new RouletteTimeline(0, 0, 1.0));
    }

    @Test
    void anUnusableMultiplierFallsBackToTheNormalDuration() {
        RouletteTimeline normal = new RouletteTimeline(5, 1, 1.0);

        assertThat(new RouletteTimeline(5, 1, 0).totalTicks()).isEqualTo(normal.totalTicks());
        assertThat(new RouletteTimeline(5, 1, -3).totalTicks()).isEqualTo(normal.totalTicks());
    }
}
