package com.aristomenis.rareity.client.revenant;

import java.util.ArrayDeque;
import java.util.concurrent.Executor;

/** One decoder at a time, with bounded ownership of decoded pages. No Minecraft calls. */
public final class RevenantPageBuffer<T extends AutoCloseable> implements AutoCloseable {
    @FunctionalInterface
    public interface Decoder<T> { T decode(int page) throws Exception; }
    private record Page<T>(int index, T value) {}

    private final ArrayDeque<Page<T>> ready = new ArrayDeque<>();
    private final Executor executor;
    private final Decoder<T> decoder;
    private final int capacity, pageCount;
    private int next;
    private boolean running, closed;
    private Exception failure;

    public RevenantPageBuffer(Executor executor, Decoder<T> decoder, int pageCount, int capacity) {
        if (pageCount < 1 || capacity < 1) throw new IllegalArgumentException("Invalid page buffer size");
        this.executor = executor;
        this.decoder = decoder;
        this.pageCount = pageCount;
        this.capacity = capacity;
        schedule();
    }

    public synchronized T take(int page) {
        if (closed || ready.isEmpty() || ready.peekFirst().index() != page) return null;
        T result = ready.removeFirst().value();
        schedule();
        return result; // Ownership moves to the caller, which must close it.
    }

    public synchronized Exception failure() { return failure; }
    public synchronized int readyCount() { return ready.size(); }

    private synchronized void schedule() {
        if (running || closed || failure != null || next >= pageCount || ready.size() >= capacity) return;
        running = true;
        try {
            executor.execute(this::decode);
        } catch (RuntimeException error) {
            running = false;
            failure = error;
        }
    }

    private void decode() {
        while (true) {
            int page;
            synchronized (this) {
                if (closed || ready.size() >= capacity || next >= pageCount) {
                    running = false;
                    return;
                }
                page = next++;
            }
            T decoded;
            try {
                decoded = java.util.Objects.requireNonNull(decoder.decode(page));
            } catch (Exception error) {
                synchronized (this) {
                    failure = error;
                    running = false;
                }
                return;
            }
            synchronized (this) {
                if (closed) {
                    dispose(decoded);
                    running = false;
                    return;
                }
                ready.addLast(new Page<>(page, decoded));
            }
        }
    }

    @Override public synchronized void close() {
        if (closed) return;
        closed = true;
        while (!ready.isEmpty()) dispose(ready.removeFirst().value());
        // An in-flight decode closes its own result instead of returning it to this buffer.
    }

    private static void dispose(AutoCloseable value) {
        try { value.close(); }
        catch (Exception ignored) { /* Best-effort cleanup of other pages continues. */ }
    }
}
