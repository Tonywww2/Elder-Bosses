package com.tonywww.elder_bosses.combat.mounted;

import com.tonywww.elder_bosses.combat.damage.DamageFormula;
import java.util.Locale;

/** Separate damage channels for attacks that share a movement clock or a cooldown. */
public enum MountedDamage {
    SWEEP(1, 0.70),
    BACKSWING(1, 0.78),
    CHASE(2, 0.86),
    SLAM(3, 1.12),
    CRUSH(4, 1.25),
    COUNTER(1, 0.62),
    WIDE_COUNTER(2, 0.90),
    GLIDE(2, 0.85),
    CUTBACK(1, 0.72),
    HOOK(1, 0.74),
    SPIT(1, 0.57),
    BREAKOUT(1, 0.65),
    REENTRY(2, 0.86),
    WHIRL_FIRST(1, 0.58),
    WHIRL_SECOND(1, 0.64),
    WHIRL_FINISH(3, 0.96),
    SPLIT_IMPACT(3, 1.08),
    ROLL(1, 0.55),
    CHARGE(2, 0.70),
    FINISH(2, 0.92),
    PULSE(2, 0.75),
    UNDERTOW(2, 0.82),
    FAN(1, 0.66),
    OUTBOUND(2, 0.82),
    RETURNING(1, 0.58),
    RUSH_THROW(2, 0.82),
    STOMP(2, 0.83),
    PUNISH(3, 1.05);

    private final DamageFormula defaults;
    private final String key;

    MountedDamage(double flat, double ratio) {
        defaults = new DamageFormula(flat, ratio);
        key = name().toLowerCase(Locale.ROOT);
    }

    public DamageFormula defaults() { return defaults; }
    public String key() { return key; }

    /** A140 and A141 share one configured CRUSH formula. Other combos use distinct channels. */
    public double segmentShare(int segment) {
        if (this != CRUSH) return 1;
        return segment == 0 ? 0.4 : 0.6;
    }
}
