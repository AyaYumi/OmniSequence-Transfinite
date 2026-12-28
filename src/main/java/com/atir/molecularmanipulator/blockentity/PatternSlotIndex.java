package com.atir.molecularmanipulator.blockentity;

import com.google.common.collect.HashMultiset;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Collections;
import java.util.List;
import java.util.function.IntFunction;

/** Sparse slot order for AE, including separate occurrences of equal patterns. */
final class PatternSlotIndex<T> {
    private final IntArrayList slots = new IntArrayList();
    private final ArrayList<T> values = new ArrayList<>();
    private final List<T> view = Collections.unmodifiableList(values);
    private final HashMultiset<T> counts = HashMultiset.create();
    private final BitSet dirty = new BitSet();
    private int capacity = -1;
    private Object recipes;

    List<T> values() { return view; }
    boolean contains(T pattern) { return counts.contains(pattern); }

    void invalidate() {
        capacity = -1;
        recipes = null;
        dirty.clear();
    }

    void changed(int slot) {
        if (slot < 0) invalidate();
        else if (slot < capacity) dirty.set(slot);
    }

    void refresh(int size, Object recipeView, IntFunction<T> decode) {
        if (capacity != size || recipes != recipeView || dirty.cardinality() > 256) {
            invalidate();
            slots.clear();
            counts.clear();
            values.clear();
            for (int slot = 0; slot < size; slot++) {
                var pattern = decode.apply(slot);
                if (pattern == null) continue;
                slots.add(slot);
                values.add(pattern);
                counts.add(pattern);
            }
            capacity = size;
            recipes = recipeView;
            return;
        }
        for (int slot = dirty.nextSetBit(0); slot >= 0; slot = dirty.nextSetBit(slot + 1)) {
            var pattern = decode.apply(slot);
            int index = Arrays.binarySearch(slots.elements(), 0, slots.size(), slot);
            if (index >= 0) {
                counts.remove(values.get(index));
                if (pattern == null) {
                    slots.removeInt(index);
                    values.remove(index);
                } else values.set(index, pattern);
            } else if (pattern != null) {
                slots.add(~index, slot);
                values.add(~index, pattern);
            }
            if (pattern != null) counts.add(pattern);
        }
        dirty.clear();
    }
}
