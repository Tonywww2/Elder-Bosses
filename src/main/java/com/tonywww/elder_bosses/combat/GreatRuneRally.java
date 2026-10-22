package com.tonywww.elder_bosses.combat;

/** Only the latest unexpired, unrecovered health hit can be rallied; no absorption or passive healing. */
public final class GreatRuneRally {
    private long expiresAt;
    private double remaining;
    public void record(long tick, int window, double damage) {
        expire(tick);
        if (Double.isFinite(damage) && damage > 0) {
            remaining = damage;
            expiresAt = tick + window;
        }
    }
    public double available(long tick) { expire(tick); return remaining; }
    public void consume(long tick, double healed) {
        expire(tick);
        if (Double.isFinite(healed) && healed > 0) remaining = Math.max(0, remaining - healed);
    }
    private void expire(long tick) { if (expiresAt <= tick) remaining = 0; }
}
