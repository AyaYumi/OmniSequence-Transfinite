package com.atir.molecularmanipulator.blockentity;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PatternSlotIndexTest {
    @Test void sparseEditsDecodeOnlyChangedSlotsAndPreserveDuplicatesAndOrder() {
        var index = new PatternSlotIndex<String>();
        var slots = new String[10800];
        var recipes = new Object();
        slots[2] = slots[9010] = "A";
        index.refresh(slots.length, recipes, i -> slots[i]);
        var reads = new ArrayList<Integer>();
        slots[2] = null;
        slots[400] = "B";
        for (int slot : new int[]{400, 2, 400}) index.changed(slot);
        index.refresh(slots.length, recipes, i -> { reads.add(i); return slots[i]; });
        assertEquals(List.of(2, 400), reads);
        assertEquals(List.of("B", "A"), index.values());
        assertTrue(index.contains("A"));
        index.changed(9010);
        index.refresh(slots.length, recipes, i -> "C");
        assertFalse(index.contains("A"));
        assertEquals(List.of("B", "C"), index.values());
        index.refresh(slots.length, new Object(), i -> slots[i]);
        assertEquals(List.of("B", "A"), index.values());
        index.refresh(0, null, i -> fail());
        assertTrue(index.values().isEmpty());
        assertFalse(index.contains("B"));
    }
}
