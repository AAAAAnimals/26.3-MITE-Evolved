package com.mite.content;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.Executor;
import java.util.function.Supplier;

/**
 * Serial provider ownership: work readiness does not release the publication gate.
 * Reserve with create, store the exact ticket, then start it. Identities use ==,
 * never equals/coordinates. A failure or explicit cancellation poisons this queue;
 * remaining suppliers never start. This intentionally does not recover partial RNG work.
 * No user supplier, executor or future completion runs while holding the queue monitor.
 */
public final class MiteUnderworldPopulationQueue {
    private final ArrayDeque<Ticket> pending = new ArrayDeque<>();
    private final IdentityHashMap<Object, Ticket> active = new IdentityHashMap<>();
    private Throwable failure;

    /** Reserve admission order before any work can execute. Active identity reuse is an error. */
    public Ticket create(Object identity) {
        Objects.requireNonNull(identity, "identity");
        Ticket ticket;
        Throwable stopped;
        synchronized (this) {
            if (active.containsKey(identity)) throw new IllegalStateException("Identity already owns a population ticket");
            ticket = new Ticket(identity);
            stopped = failure;
            if (stopped == null) {
                pending.addLast(ticket);
                active.put(identity, ticket);
            } else {
                ticket.finished = true;
            }
        }
        if (stopped != null) ticket.failFutures(stopped);
        return ticket;
    }

    /** Only currently owned identities are returned; callers must retain tokens for late callbacks. */
    public synchronized Ticket find(Object identity) { return active.get(identity); }

    private void dispatch() {
        Ticket ticket;
        Executor executor;
        synchronized (this) {
            ticket = pending.peekFirst();
            if (failure != null || ticket == null || !ticket.started || ticket.dispatched || ticket.finished) return;
            ticket.dispatched = true;
            executor = ticket.executor;
        }
        try { executor.execute(ticket::runWork); }
        catch (Throwable thrown) { ticket.finish(thrown); }
    }

    private static Throwable cause(Throwable thrown) {
        while (thrown instanceof CompletionException && thrown.getCause() != null) thrown = thrown.getCause();
        return thrown;
    }

    public final class Ticket {
        private final Object identity;
        private final CompletableFuture<Void> ready = new CompletableFuture<>();
        private final CompletableFuture<Void> completion = new CompletableFuture<>();
        private Supplier<? extends CompletionStage<?>> work;
        private Executor executor;
        private boolean started, dispatched, workSucceeded, finished;

        private Ticket(Object identity) { this.identity = identity; }
        public Object identity() { return identity; }
        public boolean matches(Object candidate) { return identity == candidate; }

        /** Independent views: external completion/cancellation cannot release or corrupt this ticket. */
        public CompletableFuture<Void> ready() { return ready.copy(); }
        public CompletableFuture<Void> completion() { return completion.copy(); }

        /** Start only after the caller has stored this exact ticket for publication/failure callbacks. */
        public void start(Supplier<? extends CompletionStage<?>> work, Executor executor) {
            Objects.requireNonNull(work, "work");
            Objects.requireNonNull(executor, "executor");
            synchronized (MiteUnderworldPopulationQueue.this) {
                if (started) throw new IllegalStateException("Population ticket already started");
                started = true;
                if (finished) return;
                this.work = work;
                this.executor = executor;
            }
            dispatch();
        }

        private void runWork() {
            synchronized (MiteUnderworldPopulationQueue.this) { if (finished) return; }
            try {
                CompletionStage<?> stage = Objects.requireNonNull(work.get(), "work stage");
                stage.whenComplete((ignored, thrown) -> {
                    if (thrown != null) { finish(thrown); return; }
                    synchronized (MiteUnderworldPopulationQueue.this) {
                        if (finished) return;
                        workSucceeded = true;
                    }
                    ready.complete(null);
                    // Publication, not work readiness, releases the next ticket.
                });
            } catch (Throwable thrown) { finish(thrown); }
        }

        /**
         * Observe owner/publication-stage failure with this exact token. Success NEVER releases it.
         * Guard every stage that may fail after ready (including the holder publication result).
         * Cancel the input stage or call cancel(); cancelling the returned view alone is isolated.
         */
        public <T> CompletableFuture<T> guard(CompletionStage<T> stage) {
            Objects.requireNonNull(stage, "stage");
            CompletableFuture<T> observed = new CompletableFuture<>();
            try {
                stage.whenComplete((value, thrown) -> {
                    if (thrown != null) {
                        finish(thrown);
                        observed.completeExceptionally(cause(thrown));
                    } else observed.complete(value);
                });
            } catch (Throwable thrown) {
                finish(thrown);
                observed.completeExceptionally(cause(thrown));
            }
            return observed;
        }

        /**
         * Successful finish means the holder has published; requires successful work readiness.
         * Failure may finish even a queued ticket and hard-fails all current/future admissions.
         * Idempotent by exact token: late/double callbacks cannot finish a successor.
         */
        public boolean finish(Throwable thrown) {
            List<Ticket> doomed = null;
            Throwable stopped = thrown == null ? null : cause(thrown);
            synchronized (MiteUnderworldPopulationQueue.this) {
                if (finished) return false; // EXACT_TOKEN_IDEMPOTENCE
                if (stopped == null) {
                    if (pending.peekFirst() != this || !workSucceeded)
                        throw new IllegalStateException("Publication before successful ticket work");
                    finished = true;
                    pending.removeFirst();
                    active.remove(identity);
                } else {
                    failure = stopped;
                    doomed = new ArrayList<>(pending);
                    for (Ticket ticket : doomed) ticket.finished = true;
                    pending.clear();
                    active.clear();
                }
            }
            if (doomed != null) {
                for (Ticket ticket : doomed) ticket.failFutures(stopped);
            } else {
                completion.complete(null);
                dispatch();
            }
            return true;
        }

        public boolean cancel() { return finish(new CancellationException("Population ticket cancelled")); }

        private void failFutures(Throwable thrown) {
            ready.completeExceptionally(thrown);
            completion.completeExceptionally(thrown);
        }
    }
}
