package com.songoda.ultimatekits.persistence;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

class WriteQueueTest {

    @Test
    void writesRunInTheOrderTheyWereSubmittedEvenWhenTheFirstIsSlow() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(4);
        try {
            WriteQueue writes = new WriteQueue(pool);
            List<String> order = new CopyOnWriteArrayList<>();

            writes.submit(() -> {
                sleepBriefly();
                order.add("insert");
            }, () -> "insert failed");
            writes.submit(() -> order.add("delete"), () -> "delete failed").join();

            assertThat(order).containsExactly("insert", "delete");
        } finally {
            shutDown(pool);
        }
    }

    @Test
    void readsSeeEveryWriteSubmittedBeforeThem() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(4);
        try {
            WriteQueue writes = new WriteQueue(pool);
            List<String> rows = new CopyOnWriteArrayList<>(List.of("owed"));

            writes.submit(() -> {
                sleepBriefly();
                rows.clear();
            }, () -> "delete failed");
            List<String> read = writes.readAfterPendingWrites(() -> List.copyOf(rows)).join();

            assertThat(read).isEmpty();
        } finally {
            shutDown(pool);
        }
    }

    @Test
    void aFailedWriteDoesNotStopTheWritesQueuedBehindIt() {
        WriteQueue writes = new WriteQueue(Runnable::run);
        List<String> order = new CopyOnWriteArrayList<>();

        writes.submit(() -> {
            throw new IllegalStateException("database down");
        }, () -> "the failing write");
        writes.submit(() -> order.add("later"), () -> "later failed").join();

        assertThat(order).containsExactly("later");
    }

    @Test
    void theReturnedFutureCompletesNormallyEvenWhenTheWriteThrew() {
        WriteQueue writes = new WriteQueue(Runnable::run);

        assertThat(writes.submit(() -> {
            throw new IllegalStateException("database down");
        }, () -> "the failing write").join()).isNull();
    }

    @Test
    void aFailedReadIsReportedThroughItsFuture() {
        WriteQueue writes = new WriteQueue(Runnable::run);

        assertThat(writes.readAfterPendingWrites(() -> {
            throw new IllegalStateException("database down");
        })).isCompletedExceptionally();
    }

    @Test
    void writesRunOnTheSuppliedExecutor() {
        List<Runnable> submitted = new CopyOnWriteArrayList<>();
        WriteQueue writes = new WriteQueue(submitted::add);

        writes.submit(() -> {
        }, () -> "never run");

        assertThat(submitted).hasSize(1);
    }

    @Test
    void aQueueWithoutAnExecutorRunsWritesOnItsOwnNamedThread() {
        List<String> threads = new CopyOnWriteArrayList<>();
        WriteQueue writes = new WriteQueue();
        try {
            writes.submit(() -> threads.add(Thread.currentThread().getName()), () -> "failed").join();

            assertThat(threads).containsExactly(WriteQueue.THREAD_NAME);
            assertThat(threads.get(0)).isNotEqualTo(Thread.currentThread().getName());
        } finally {
            writes.close();
        }
    }

    @Test
    void closeWaitsForTheOutstandingWrites() {
        List<String> applied = new CopyOnWriteArrayList<>();
        WriteQueue writes = new WriteQueue();

        writes.submit(() -> {
            sleepBriefly();
            applied.add("delete");
        }, () -> "delete failed");
        writes.close();

        assertThat(applied).containsExactly("delete");
    }

    @Test
    void writesSubmittedAfterCloseRunOnTheCallingThread() {
        List<String> threads = new CopyOnWriteArrayList<>();
        WriteQueue writes = new WriteQueue();
        writes.close();

        writes.submit(() -> threads.add(Thread.currentThread().getName()), () -> "failed").join();

        assertThat(threads).containsExactly(Thread.currentThread().getName());
    }

    @Test
    void aWriteAfterAnInterruptedCloseIsStillApplied() {
        List<String> threads = new CopyOnWriteArrayList<>();
        WriteQueue writes = new WriteQueue();

        Thread.currentThread().interrupt();
        writes.close();
        Thread.interrupted();

        writes.submit(() -> threads.add(Thread.currentThread().getName()), () -> "the late write").join();

        assertThat(threads).containsExactly(Thread.currentThread().getName());
    }

    @Test
    void readsSubmittedAfterCloseStillRun() {
        WriteQueue writes = new WriteQueue();
        writes.close();

        assertThat(writes.readAfterPendingWrites(() -> "rows").join()).isEqualTo("rows");
    }

    @Test
    void aWriteThatThrowsAfterCloseIsLoggedRatherThanPropagated() {
        WriteQueue writes = new WriteQueue();
        writes.close();

        assertThat(writes.submit(() -> {
            throw new IllegalStateException("database down");
        }, () -> "the failing late write").join()).isNull();
    }

    @Test
    void closingTwiceIsHarmless() {
        WriteQueue writes = new WriteQueue();

        writes.close();
        writes.close();

        assertThat(writes.readAfterPendingWrites(() -> "still usable").join()).isEqualTo("still usable");
    }

    @Test
    void aWriteSubmittedWhileCloseIsDrainingStillRunsBehindTheQueuedWork() throws Exception {
        WriteQueue writes = new WriteQueue();
        List<String> order = new CopyOnWriteArrayList<>();
        CountDownLatch queuedWriteStarted = new CountDownLatch(1);
        writes.submit(() -> {
            queuedWriteStarted.countDown();
            sleepBriefly();
            order.add("queued");
        }, () -> "the queued write");

        Thread closer = new Thread(writes::close, "closer");
        closer.start();
        assertThat(queuedWriteStarted.await(5, TimeUnit.SECONDS)).isTrue();
        awaitDraining(closer);

        writes.submit(() -> order.add("late"), () -> "the late write").join();
        closer.join();

        assertThat(order).containsExactly("queued", "late");
    }

    @Test
    void aSecondCloseWaitsForTheFirstDrainRatherThanReturningEarly() throws Exception {
        WriteQueue writes = new WriteQueue();
        List<String> applied = new CopyOnWriteArrayList<>();
        CountDownLatch queuedWriteStarted = new CountDownLatch(1);
        writes.submit(() -> {
            queuedWriteStarted.countDown();
            sleepBriefly();
            applied.add("queued");
        }, () -> "the queued write");

        Thread closer = new Thread(writes::close, "closer");
        closer.start();
        assertThat(queuedWriteStarted.await(5, TimeUnit.SECONDS)).isTrue();
        awaitDraining(closer);

        writes.close();

        assertThat(applied).containsExactly("queued");
        closer.join();
    }

    @Test
    void closeGivesUpRatherThanWaitingForever() throws Exception {
        ExecutorService pool = Executors.newSingleThreadExecutor();
        CountDownLatch release = new CountDownLatch(1);
        try {
            WriteQueue writes = new WriteQueue(pool, Duration.ofMillis(50));
            writes.submit(() -> await(release), () -> "the stuck write");

            long start = System.nanoTime();
            writes.close();

            assertThat(Duration.ofNanos(System.nanoTime() - start)).isLessThan(Duration.ofSeconds(5));
        } finally {
            release.countDown();
            shutDown(pool);
        }
    }

    @Test
    void closeKeepsTheInterruptFlagIfItIsInterruptedWhileDraining() throws Exception {
        ExecutorService pool = Executors.newSingleThreadExecutor();
        CountDownLatch release = new CountDownLatch(1);
        boolean stillInterrupted;
        try {
            WriteQueue writes = new WriteQueue(pool, Duration.ofSeconds(5));
            writes.submit(() -> await(release), () -> "the stuck write");

            Thread.currentThread().interrupt();
            writes.close();
            stillInterrupted = Thread.interrupted();
        } finally {
            release.countDown();
            shutDown(pool);
        }

        assertThat(stillInterrupted).isTrue();
    }

    private static void awaitDraining(Thread closer) {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (closer.getState() != Thread.State.TIMED_WAITING && System.nanoTime() < deadline) {
            Thread.onSpinWait();
        }
        assertThat(closer.getState()).isEqualTo(Thread.State.TIMED_WAITING);
    }

    private static void await(CountDownLatch release) {
        try {
            assertThat(release.await(5, TimeUnit.SECONDS)).isTrue();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static void shutDown(ExecutorService pool) throws InterruptedException {
        pool.shutdown();
        assertThat(pool.awaitTermination(5, TimeUnit.SECONDS)).isTrue();
    }

    private static void sleepBriefly() {
        try {
            Thread.sleep(50);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
