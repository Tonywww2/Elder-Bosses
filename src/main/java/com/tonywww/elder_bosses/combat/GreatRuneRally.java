package com.tonywww.elder_bosses.combat;

import java.util.ArrayDeque;

/**
 * Only the latest unexpired, unrecovered health hit can be rallied; no absorption or passive healing.
 * Conversions are throttled by a pause after each one and a rolling one-second cap.
 */
public final class GreatRuneRally {
    public static final int SECOND_TICKS = 20;
    private record Conversion(long tick, double amount) {}
    private final ArrayDeque<Conversion> recent = new ArrayDeque<>();
    private long expiresAt;
    private long nextConversion = Long.MIN_VALUE;
    private double remaining;
    public void record(long tick, int window, double damage) {
        expire(tick);
        if (Double.isFinite(damage) && damage > 0) {
            remaining = damage;
            expiresAt = tick + window;
        }
    }
    public double available(long tick) { expire(tick); return remaining; }
    /** Rally health that may be converted now: none during the pause, at most what the last second leaves. */
    public double convertible(long tick, double perSecondLimit) {
        expire(tick);
        if (tick < nextConversion || !(perSecondLimit > 0)) return 0;
        while (!recent.isEmpty() && recent.peekFirst().tick() <= tick - SECOND_TICKS) recent.removeFirst();
        double used = 0;
        for (var conversion : recent) used += conversion.amount();
        return Math.min(remaining, Math.max(0, perSecondLimit - used));
    }
    /** Spend actually healed rally health; a real conversion starts the next pause. */
    public void consume(long tick, double healed, int intervalTicks) {
        expire(tick);
        if (!Double.isFinite(healed) || healed <= 0) return;
        remaining = Math.max(0, remaining - healed);
        recent.addLast(new Conversion(tick, healed));
        nextConversion = tick + Math.max(0, intervalTicks);
    }
    private void expire(long tick) { if (expiresAt <= tick) remaining = 0; }
}
