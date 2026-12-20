package com.tonywww.elder_bosses.combat.mounted;

import static com.tonywww.elder_bosses.arena.MountedScale.distance;

import com.tonywww.elder_bosses.arena.MountedArenaSite;
import net.minecraft.world.phys.Vec3;

/** Shared tick clock and world-space paths for the mounted training encounter.
 *  All paths use a locked, horizontal unit forward vector. */
public final class MountedPattern {
    public enum Move {
        IDLE, APPROACH, SWEEP, SPLIT, SHORT_SPLIT, PULSE, RELAY, LANDING, STAGGER, UNDERTOW, FAN,
        BACKSWING, CHASE, SLAM, CRUSH, COUNTER, WIDE_COUNTER, GLIDE, CUTBACK, HOOK, SPIT,
        BREAKOUT, REENTRY, WHIRL, ORBIT, RETREAT, TURN, DORMANT, INTRO, LEASH, DEFEATED,
        RUSH_THROW, STOMP, REVERSE_SWEEP, CLOSE_GLIDE, RETURN_CUT, PUNISH, GALLOP, WHEEL
    }

    private static final double WAVE_SPEED = distance(0.55);
    private static final double WAVE_LIMIT = MountedArenaSite.RADIUS;
    private static final int SHORT_CUT = 92 - 64;

    private MountedPattern() {}

    public static boolean split(Move move) {
        return move == Move.SPLIT || move == Move.SHORT_SPLIT;
    }

    public static int duration(Move move) {
        return switch (move) {
            // Stagger ends on the shared tracker's deadline, independently of attack playback.
            case IDLE, APPROACH, STAGGER, DORMANT, LEASH -> 0;
            case INTRO -> 24;
            case DEFEATED -> 70;
            case LANDING -> 8;
            case SWEEP, HOOK -> 36;
            case BACKSWING -> 34;
            case CHASE, SPIT -> 42;
            case SLAM -> 53;
            case CRUSH -> 60;
            case COUNTER -> 32;
            case WIDE_COUNTER -> 44;
            case GLIDE -> 50;
            case CUTBACK -> 46;
            case BREAKOUT, REENTRY -> 48;
            case WHIRL -> 87;
            case ORBIT -> 20;
            case RETREAT -> 15;
            case TURN -> 10;
            case GALLOP -> 48;
            case WHEEL -> 30;
            case SPLIT -> 136;
            case SHORT_SPLIT -> 136 - SHORT_CUT;
            case PULSE -> 150;
            case RELAY -> 94;
            case RUSH_THROW -> 70;
            case STOMP, REVERSE_SWEEP, RETURN_CUT -> 48;
            case CLOSE_GLIDE, PUNISH -> 44;
            case UNDERTOW -> 124;
            case FAN -> 84;
        };
    }

    /** Pick the horizontal tangent that turns least from the approach direction. */
    public static Vec3 tangent(Vec3 arena, Vec3 point, Vec3 forward) {
        double x = point.z - arena.z, z = arena.x - point.x;
        double length = Math.hypot(x, z);
        if (length < 1.0e-6) {
            double facing = Math.hypot(forward.x, forward.z);
            return facing < 1.0e-6 ? new Vec3(0, 0, 1) : new Vec3(forward.x / facing, 0, forward.z / facing);
        }
        if (x * forward.x + z * forward.z < 0) length = -length;
        return new Vec3(x / length, 0, z / length);
    }

    /** Apply once to the action clock, before querying any split path or window. */
    public static float phase(Move move, float tick) {
        return move == Move.SHORT_SPLIT && tick >= 64 ? tick + SHORT_CUT : tick;
    }

    public static boolean detached(float phase) {
        return phase >= 12 && phase < 114;
    }

    public static boolean horseVisible(float phase) {
        return (phase >= 38 && phase < 64) || (phase >= 67 && phase < 92)
                || (phase >= 95 && phase < 114);
    }

    public static boolean charging(float phase) {
        return (phase >= 50 && phase < 63) || (phase >= 78 && phase < 92);
    }

    public static Vec3 rider(Vec3 origin, Vec3 center, Vec3 forward, Move move, float phase) {
        if (phase <= 12) return origin;
        if (phase < 28) {
            double t = (phase - 12) / 16.0;
            return origin.lerp(center, t).add(0, distance(14) * t * (1 - t), 0);
        }
        if (phase < 36 || phase >= 100) return center;
        double offset;
        if (phase < 64) {
            offset = 6 * ease(phase, 36, 48);
        } else if (phase < 92) {
            offset = 6 - 12 * ease(phase, 64, 76);
        } else {
            // The short chain skipped the reverse roll. Return from the original side.
            offset = (move == Move.SHORT_SPLIT ? 6 : -6) * (1 - ease(phase, 92, 100));
        }
        return center.add(forward.scale(distance(offset)));
    }

    public static Vec3 laneStart(Vec3 center, Vec3 forward, int lane) {
        return local(center, forward, lane == 0 ? -9 : 9, -4.5);
    }

    public static Vec3 laneEnd(Vec3 center, Vec3 forward, int lane) {
        return local(center, forward, lane == 0 ? 9 : -9, 4.5);
    }

    public static Vec3 horse(Vec3 center, Vec3 forward, float phase) {
        if (phase >= 111) return center;
        if (phase >= 92) {
            // Curve in from the flank. Face forward for the final three ticks at the saddle.
            double remaining = 1 - ease(phase, 95, 111);
            return local(center, forward, -4 * remaining * remaining, -5 * remaining);
        }
        int lane = phase < 64 ? 0 : 1;
        double t = lane == 0 ? (phase - 50) / 12.0
                : phase < 85 ? (phase - 78) / 14.0 : 0.5 + (phase - 85) / 12.0;
        return laneStart(center, forward, lane).lerp(laneEnd(center, forward, lane), clamp(t));
    }

    private static Vec3 local(Vec3 center, Vec3 forward, double side, double ahead) {
        return center.add(distance(forward.z * side + forward.x * ahead), 0,
                distance(forward.z * ahead - forward.x * side));
    }

    private static double clamp(double t) {
        return Math.max(0, Math.min(1, t));
    }

    private static double ease(double phase, int start, int end) {
        double t = clamp((phase - start) / (end - start));
        return t * t * (3 - 2 * t);
    }

    public static int waveStart(int index) {
        return 44 + 24 * index;
    }

    public static double waveRadius(int index, float tick) {
        double radius = (tick - waveStart(index)) * WAVE_SPEED;
        return radius >= 0 && radius <= WAVE_LIMIT ? radius : -1;
    }

    /** Sweep the feet and the expanding ring together over [tick - 1, tick] on a flat arena. */
    public static boolean waveHits(int index, int tick, Vec3 center, Vec3 previousFeet,
                                   Vec3 feet, double halfWidth, MountedRanges ranges) {
        double r = (tick - 1 - waveStart(index)) * WAVE_SPEED;
        double from = Math.max(0, -r / WAVE_SPEED);
        double to = Math.min(1, (WAVE_LIMIT - r) / WAVE_SPEED);
        return bandHits(center, previousFeet, feet, halfWidth, r, WAVE_SPEED, from, to, ranges, Move.PULSE);
    }

    /** Signed speed also handles inward travel. The interval is already clipped to the wave's sector. */
    static boolean bandHits(Vec3 center, Vec3 previousFeet, Vec3 feet, double halfWidth,
                            double r, double speed, double from, double to, MountedRanges ranges, Move move) {
        if (from > to) return false;

        // Clip the interval to when the feet are within the wave's height.
        double height = ranges.waveHeight(move);
        double y = previousFeet.y - center.y;
        double dy = feet.y - previousFeet.y;
        if (dy == 0) {
            if (Math.abs(y) > height) return false;
        } else {
            double a = (-height - y) / dy;
            double b = (height - y) / dy;
            from = Math.max(from, Math.min(a, b));
            to = Math.min(to, Math.max(a, b));
            if (from > to) return false;
        }

        double x = previousFeet.x - center.x, z = previousFeet.z - center.z;
        double dx = feet.x - previousFeet.x, dz = feet.z - previousFeet.z;
        double margin = ranges.waveWidth(move) * 0.5 + halfWidth;
        double first = Math.hypot(x + from * dx, z + from * dz) - (r + from * speed);
        double last = Math.hypot(x + to * dx, z + to * dz) - (r + to * speed);
        // Distance minus a linear radius is convex. Both endpoints inside the hole
        // means the entire interval is safe. Otherwise test the outer edge.
        if (Math.max(first, last) < -margin) return false;
        if (Math.min(first, last) <= margin) return true;

        // A quick crossing can miss both endpoints. Check the interior minimum of
        // |position(t)|² - (radius(t) + margin)² without sampling or a square root.
        double quadratic = dx * dx + dz * dz - speed * speed;
        if (quadratic <= 0) return false;
        double t = ((r + margin) * speed - x * dx - z * dz) / quadratic;
        return t > from && t < to && Math.hypot(x + dx * t, z + dz * t) <= r + speed * t + margin;
    }
}
