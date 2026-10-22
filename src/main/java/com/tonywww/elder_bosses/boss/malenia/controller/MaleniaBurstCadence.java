package com.tonywww.elder_bosses.boss.malenia.controller;

/** A cancelled action never consumes a link; rest follows four to six completed skills. */
public final class MaleniaBurstCadence {
    private int remaining;

    public void start(long seed) {
        if (remaining == 0) remaining = 4 + (int) Long.remainderUnsigned(seed, 3);
    }

    public boolean complete() {
        if (remaining == 0) return true;
        return --remaining == 0;
    }

    public boolean mayShortenRecovery() { return remaining > 1; }
    public int remaining() { return remaining; }
    public void reset() { remaining = 0; }
}
