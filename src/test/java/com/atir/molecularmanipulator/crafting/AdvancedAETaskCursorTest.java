package com.atir.molecularmanipulator.crafting;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.NoSuchElementException;
import org.junit.jupiter.api.Test;

class AdvancedAETaskCursorTest {
    private long now;
    private int starts;
    private final AdvancedAETaskCursor<Integer> cursor = new AdvancedAETaskCursor<>(() -> now);
    private final LinkedHashSet<Integer> tasks = new LinkedHashSet<>(List.of(1, 2, 3, 4));

    private Iterator<Integer> pass() {
        return cursor.resume(tasks, () -> {
            starts++;
            return tasks.iterator();
        });
    }

    @Test
    void exhaustedCallsDoNotSkipTheFirstUntriedTask() {
        cursor.beginTick();
        var first = pass();
        assertEquals(1, first.next());
        assertTrue(cursor.allowExtraction());
        now += 1_999_999;
        assertTrue(first.hasNext());
        now++;
        assertEquals(2, first.next());
        assertTrue(cursor.allowExtraction(), "A task admitted at the time boundary gets its first attempt");
        assertFalse(cursor.allowExtraction(), "A second provider shares the same budget");
        assertFalse(first.hasNext());
        for (int i = 0; i < 10; i++) assertFalse(pass().hasNext());
        cursor.beginTick();
        assertEquals(3, pass().next());
        assertEquals(1, starts, "Resuming a partial pass must not scan from the start");
    }

    @Test
    void oneAttemptPerTickEventuallyReachesEveryReadyTask() {
        for (int i = 5; i <= 200; i++) tasks.add(i);
        for (int i = 1; i <= 200; i++) {
            cursor.beginTick();
            now += 3_000_000;
            var pass = pass();
            assertEquals(i, pass.next());
            assertTrue(cursor.allowExtraction());
            if (i > 160) pass.remove();
            assertFalse(pass.hasNext());
        }
        assertEquals(160, tasks.size());
        assertEquals(1, starts);
    }

    @Test
    void operationLimitResumesMidPassAndRemovalsSurviveWraparound() {
        cursor.beginTick();
        var first = pass();
        assertEquals(1, first.next());
        assertEquals(2, first.next());
        var second = pass();
        assertThrows(IllegalStateException.class, second::remove);
        var seen = new ArrayList<Integer>();
        while (second.hasNext()) {
            int task = second.next();
            seen.add(task);
            if (task == 4 || task == 1) second.remove();
        }
        assertEquals(List.of(3, 4, 1, 2), seen);
        assertThrows(NoSuchElementException.class, second::next);
        assertEquals(List.of(2, 3), List.copyOf(tasks));
        assertEquals(3, pass().next());
    }

    @Test
    void lateRemovalCannotDeleteTheReplacementJobsTask() {
        cursor.beginTick();
        var old = pass();
        assertEquals(1, old.next());
        assertTrue(old.hasNext());
        cursor.resetJob();
        var replacement = new LinkedHashSet<>(List.of(5, 6));
        var active = cursor.resume(replacement, replacement::iterator);
        assertEquals(5, active.next());
        old.remove();
        assertFalse(old.hasNext());
        assertFalse(tasks.contains(1));
        assertEquals(List.of(5, 6), List.copyOf(replacement));
        assertEquals(6, cursor.resume(replacement, replacement::iterator).next());
    }

    @Test
    void replacingAJobClearsPositionButDoesNotRenewTheCpuBudget() {
        cursor.beginTick();
        assertEquals(1, pass().next());
        assertTrue(cursor.allowExtraction());
        now += 2_000_000;
        cursor.resetJob();
        assertFalse(pass().hasNext());
        cursor.beginTick();
        assertEquals(1, pass().next());
        tasks.remove(2);
        assertEquals(1, pass().next());
        var replacement = new LinkedHashSet<>(List.of(5, 6, 7));
        assertEquals(5, cursor.resume(replacement, replacement::iterator).next());
        tasks.clear();
        assertFalse(pass().hasNext());
    }
}
