package com.songoda.ultimatekits.persistence;

import net.vortexdevelopment.vinject.annotation.component.Component;

import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Runs repository work off the main thread in the order it was submitted, so a delete can never
 * overtake the insert of the same record and a read can never miss a write issued before it. A
 * failed write is logged and does not stop the work queued behind it; the in-memory state stays
 * authoritative for the session.
 */
@Component
public final class WriteQueue {

    static final String THREAD_NAME = "UltimateKits-write-queue";
    private static final Duration DRAIN_TIMEOUT = Duration.ofSeconds(10);
    private static final Logger LOGGER = Logger.getLogger(WriteQueue.class.getName());

    private final Executor executor;
    private final ExecutorService ownedExecutor;
    private final Duration drainTimeout;
    private CompletableFuture<Void> tail = CompletableFuture.completedFuture(null);
    private boolean closed;
    private boolean terminated;

    public WriteQueue() {
        this.ownedExecutor = Executors.newSingleThreadExecutor(WriteQueue::writeThread);
        this.executor = ownedExecutor;
        this.drainTimeout = DRAIN_TIMEOUT;
    }

    public WriteQueue(Executor executor) {
        this(executor, DRAIN_TIMEOUT);
    }

    WriteQueue(Executor executor, Duration drainTimeout) {
        this.executor = executor;
        this.ownedExecutor = null;
        this.drainTimeout = drainTimeout;
    }

    public CompletableFuture<Void> submit(Runnable write, Supplier<String> whatFailed) {
        synchronized (this) {
            if (!terminated) {
                tail = logFailure(tail.thenRunAsync(write, executor), whatFailed);
                return tail;
            }
        }
        return logFailure(CompletableFuture.runAsync(write, Runnable::run), whatFailed);
    }

    /**
     * Runs the read behind every write submitted so far, so it cannot observe state the queue has
     * not applied yet. It does not hold up writes submitted after it.
     */
    public <T> CompletableFuture<T> readAfterPendingWrites(Supplier<T> read) {
        synchronized (this) {
            if (!terminated) {
                return tail.thenApplyAsync(applied -> read.get(), executor);
            }
        }
        return CompletableFuture.supplyAsync(read, Runnable::run);
    }

    /**
     * Waits for the outstanding work and stops the queue's own thread. Work submitted afterwards
     * runs on the calling thread, so a write issued late in shutdown still reaches the database.
     * That is safe because the executor is only shut down once the queue has drained, so there is
     * no unapplied work for a late write to overtake. A concurrent second caller waits for the
     * same drain.
     */
    public synchronized void close() {
        if (closed) {
            return;
        }
        closed = true;
        awaitDrain(tail);
        if (ownedExecutor != null && tail.isDone()) {
            ownedExecutor.shutdown();
            terminated = true;
        }
    }

    private void awaitDrain(CompletableFuture<Void> outstanding) {
        try {
            outstanding.get(drainTimeout.toMillis(), TimeUnit.MILLISECONDS);
        } catch (TimeoutException e) {
            LOGGER.warning(() -> "Gave up waiting for the outstanding database writes after "
                    + drainTimeout.toMillis() + " ms; they stay queued and later writes stay behind them");
        } catch (ExecutionException e) {
            LOGGER.log(Level.WARNING, e, () -> "The outstanding database writes ended in an error");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            LOGGER.warning(() -> "Interrupted while waiting for the outstanding database writes");
        }
    }

    private static CompletableFuture<Void> logFailure(CompletableFuture<Void> write, Supplier<String> whatFailed) {
        return write.exceptionally(error -> {
            LOGGER.log(Level.WARNING, error, whatFailed);
            return null;
        });
    }

    private static Thread writeThread(Runnable task) {
        Thread thread = new Thread(task, THREAD_NAME);
        thread.setDaemon(true);
        return thread;
    }
}
