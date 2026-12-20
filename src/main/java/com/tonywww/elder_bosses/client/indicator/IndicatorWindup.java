package com.tonywww.elder_bosses.client.indicator;

import com.tonywww.elder_bosses.network.IndicatorSnapshotPacket;

/** Visual clock for a networked attack. Neither aim lock nor a change of slot restarts it. */
public record IndicatorWindup(long start, long impact) {
    private static final int MAX_TICKS = 24;
    private static final int PHANTOM_FOLLOW_UP = 12;

    public static IndicatorWindup from(IndicatorSnapshotPacket packet, long received) {
        long start = packet.startTick();
        long impact = packet.activeTick();
        // A follow-up reuses the phantom's arrival time to keep its model alive.
        // Its lane has its own lead. The first flight is visible from launch.
        if (packet.indicatorId().contains(":scarlet_phantoms:phantom_") && packet.lockTick() > start) {
            start = Math.max(start, impact - PHANTOM_FOLLOW_UP);
        }
        // For a late packet, fit the warning into the remaining time. Never
        // push a danger cue past the server's impact to compensate for lag.
        return new IndicatorWindup(Math.min(impact, Math.max(start, received)), impact);
    }

    private double duration() {
        return Math.min(MAX_TICKS, impact - start);
    }

    private static double reveal(double duration) {
        return Math.min(2, duration * 0.125);
    }

    /** Outline first, then a constant-speed front and a solid red rim until contact. */
    public IndicatorProgress sample(double now) {
        if (now >= impact) return IndicatorProgress.ACTIVE;
        double duration = duration();
        double fillStart = impact - duration + reveal(duration);
        if (now <= fillStart) return IndicatorProgress.EMPTY;
        double hold = Math.min(duration * 0.4, Math.max(1, Math.round(duration / 5)));
        if (now >= impact - hold) return IndicatorProgress.READY;
        return new IndicatorProgress((now - fillStart) / (impact - hold - fillStart), false);
    }

    /** Long preparations show a subdued outline before the countdown. */
    public float strength(double now) {
        if (now < start) return 0;
        if (now >= impact) return 1;
        double duration = duration();
        double onset = impact - duration;
        if (now < onset) return 0.4F;
        double fraction = Math.min(1, (now - onset) / reveal(duration));
        return (float) (0.4 + 0.6 * fraction);
    }
}
