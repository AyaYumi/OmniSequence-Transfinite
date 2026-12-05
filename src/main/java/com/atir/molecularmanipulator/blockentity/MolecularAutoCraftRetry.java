package com.atir.molecularmanipulator.blockentity;

/** Successful slots run every tick. Persistent waits are bounded to one second. */
final class MolecularAutoCraftRetry {
    private long nextAttempt = Long.MIN_VALUE;
    private int delay = 5;

    boolean ready(long tick) {
        return tick >= nextAttempt;
    }

    void blocked(long tick) {
        nextAttempt = tick + delay;
        delay = Math.min(20, delay * 2);
    }

    void waiting(long tick, int phase) {
        if (nextAttempt == Long.MIN_VALUE) {
            nextAttempt = tick + 1;
            return;
        }
        // Different slots and machines should not all poll the same ME grid on the same tick.
        int untilPhase = 1 + Math.floorMod(phase - (int) Math.floorMod(tick, delay) - 1, delay);
        nextAttempt = tick + untilPhase;
        delay = Math.min(20, delay * 2);
    }

    void reset() {
        nextAttempt = Long.MIN_VALUE;
        delay = 5;
    }
}
