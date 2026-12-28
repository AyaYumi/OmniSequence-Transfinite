package com.atir.molecularmanipulator.crafting;

import java.util.Iterator;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/** One CPU's extraction slice and position in AdvancedAE's job task map. */
final class AdvancedAETaskCursor<T> {
    private static final long SLICE_NANOS = 2_000_000;
    private final LongSupplier clock;
    private long started;
    private boolean attempted;
    private boolean firstExtraction;
    private Set<T> tasks;
    private Iterator<T> cursor;
    private int expectedSize;

    AdvancedAETaskCursor(LongSupplier clock) {
        this.clock = clock;
    }

    void beginTick() {
        started = clock.getAsLong();
        attempted = false;
    }

    void resetJob() {
        tasks = null;
        cursor = null;
        firstExtraction = false;
    }

    private boolean hasBudget() {
        return !attempted || clock.getAsLong() - started < SLICE_NANOS;
    }

    boolean allowExtraction() {
        // The task was admitted before next(). Only additional providers need a fresh check.
        if (!firstExtraction && !hasBudget()) return false;
        firstExtraction = false;
        attempted = true;
        return true;
    }

    Iterator<T> resume(Set<T> entries, Supplier<Iterator<T>> fromStart) {
        // AdvancedAE builds the map once and removes finished tasks via this iterator.
        if (tasks != entries || expectedSize != entries.size()) {
            tasks = entries;
            expectedSize = entries.size();
            cursor = null;
        }
        return new Iterator<>() {
            // A pass can wrap once, but must not retry its own blocked tasks.
            private int remaining = entries.size();
            private boolean admitted;
            private Iterator<T> last;

            @Override
            public boolean hasNext() {
                if (tasks != entries) return false;
                if (!admitted) admitted = remaining > 0 && hasBudget();
                return admitted;
            }

            @Override
            public T next() {
                if (!hasNext()) throw new NoSuchElementException();
                if (cursor == null || !cursor.hasNext()) cursor = fromStart.get();
                T task = cursor.next();
                remaining--;
                admitted = false;
                last = cursor;
                firstExtraction = true;
                return task;
            }

            @Override
            public void remove() {
                if (last == null) throw new IllegalStateException();
                // A provider callback can finish the job before AdvancedAE removes the task.
                last.remove();
                if (last == cursor) expectedSize--;
                last = null;
            }
        };
    }
}
