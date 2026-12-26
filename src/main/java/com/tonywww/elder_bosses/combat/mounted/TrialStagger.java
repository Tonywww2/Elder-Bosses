package com.tonywww.elder_bosses.combat.mounted;

import com.tonywww.elder_bosses.combat.state.StaggerTracker;
import com.tonywww.elder_bosses.combat.state.StaggerTracker.StaggerState;
import com.tonywww.elder_bosses.platforms.config.MountedTrialSettings;
import java.util.UUID;

/** Single server-side balance meter for both actors. Pending damage breaks the action before its next hit. */
final class TrialStagger {
    private record Source(UUID attacker, String kind) {}

    // He leaps, charges and casts out of reach for much of a fight. The shared 120 ticks drained the meter
    // between openings, so it only drains once nobody has landed a hit for half a minute.
    private static final int DECAY_DELAY_TICKS = 600;

    private final StaggerTracker<Source> tracker = StaggerTracker.withDefaults(1);
    private MountedTrialSettings settings;
    private double maximum = 1;

    void configure(MountedTrialSettings current, double healthLimit, long now) {
        if (healthLimit != maximum && healthLimit > 0) {
            maximum = healthLimit;
            tracker.resizePhaseMaximumHealth(maximum, now);
        }
        if (current.equals(settings)) return;
        settings = current;
        // Retain distance falloff and duplicate protection.
        tracker.configure(1, current.staggerCapacityRatio(), current.staggerRapidWindowTicks(), current.staggerRapidFraction(),
                StaggerTracker.DEFAULT_DISTANCE_BANDS, StaggerTracker.DEFAULT_SOURCE_DEDUPE_TICKS,
                DECAY_DELAY_TICKS, StaggerTracker.DEFAULT_DECAY_PER_TICK,
                current.staggerDurationTicks(), current.staggerImmunityTicks());
    }

    void hit(UUID attacker, String kind, double loss, double distance, long now) {
        tracker.applyHealthLoss(new Source(attacker, kind), loss, distance, now, true);
    }

    boolean pending(long now) {
        return tracker.state(now) == StaggerState.PENDING_STUN;
    }

    boolean stunned(long now) {
        return tracker.isStunned(now);
    }

    void land(long now) {
        tracker.triggerPendingStun(now);
    }

    void reset(long now) {
        tracker.resetForPhase(maximum, now);
    }

    /** Only replicate whole percentage changes. -1 denotes recovery protection. */
    byte meter(long now) {
        var snapshot = tracker.snapshot(now);
        return switch (snapshot.state()) {
            case IMMUNE -> -1;
            case PENDING_STUN -> 100;
            case STUNNED -> 0;
            case ACCUMULATING -> (byte) Math.min(99, Math.round(100 * snapshot.stagger() / snapshot.capacity()));
        };
    }
}
