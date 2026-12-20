package com.tonywww.elder_bosses.combat.status;

/**
 * One clock per buildup meter. The first fixed loss occurs after the delay, then at regular
 * intervals. Only a positive gain restarts the delay. Triggered effects have separate timers.
 */
public final class BuildupDecay {
    public static final int DEFAULT_DELAY_TICKS = 200;
    public static final int DEFAULT_INTERVAL_TICKS = 60;
    public static final int DEFAULT_AMOUNT = 3;
    public static final long UNSET = -1;

    private final long unitsPerTick;
    private long next = UNSET;

    public BuildupDecay() {
        this(1);
    }

    /** The source combat timeline uses microseconds while other meters use game ticks. */
    public BuildupDecay(long unitsPerTick) {
        if (unitsPerTick <= 0) throw new IllegalArgumentException("Invalid clock scale");
        this.unitsPerTick = unitsPerTick;
    }

    public void refresh(long now, int delayTicks) {
        // A zero delay permits decay on the next tick, never on a second read of this hit.
        next = after(now, Math.max(1, delayTicks));
    }

    public double advance(double buildup, long now, int intervalTicks, double amount) {
        if (next == UNSET || now < next) return buildup;
        long interval = Math.multiplyExact(unitsPerTick, intervalTicks);
        long due = (now - next) / interval + 1;
        double loss = due * amount;
        if (loss >= buildup) {
            clear();
            return 0;
        }
        // Catch up in one operation and keep the original cadence even after skipped ticks.
        next = after(next, Math.multiplyExact(due, (long) intervalTicks));
        return buildup - loss;
    }

    private long after(long now, long ticks) {
        try {
            return Math.addExact(now, Math.multiplyExact(ticks, unitsPerTick));
        } catch (ArithmeticException e) {
            throw new IllegalArgumentException("Decay exceeds the supported clock range", e);
        }
    }

    public void clear() { next = UNSET; }
    public long next() { return next; }
    public void restore(long deadline) { next = deadline; }
}
