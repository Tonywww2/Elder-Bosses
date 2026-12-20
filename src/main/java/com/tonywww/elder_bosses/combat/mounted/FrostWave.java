package com.tonywww.elder_bosses.combat.mounted;

import static com.tonywww.elder_bosses.arena.MountedScale.distance;

import com.tonywww.elder_bosses.combat.mounted.MountedPattern.Move;
import net.minecraft.world.phys.Vec3;

/** World-space footprint used by the floor indicators and the server's swept wave tests. */
public final class FrostWave {
    // TAE 3014 / B600 launches the spiral. Only the returning flames can deal damage.
    public static final int VORTEX_RELEASE = 32;
    public static final int VORTEX_FLIGHT = 20;
    private static final double SPEED = distance(0.5);

    private FrostWave() {}

    public static boolean special(Move move) {
        return move == Move.UNDERTOW || move == Move.FAN;
    }

    public static int launch(Move move) {
        return move == Move.UNDERTOW ? VORTEX_RELEASE + VORTEX_FLIGHT : 24;
    }

    public static int finish(Move move) {
        return MountedPattern.duration(move) - 24;
    }

    public static double radius(Move move, double tick) {
        if (!special(move) || tick < launch(move) || tick > finish(move)) return -1;
        return SPEED * (move == Move.UNDERTOW ? finish(move) - tick : tick - launch(move));
    }

    public static boolean covers(Move move, Vec3 forward, double dx, double dz, MountedRanges ranges) {
        double along = forward.x * dx + forward.z * dz;
        double side = Math.abs(forward.z * dx - forward.x * dz);
        return move == Move.UNDERTOW ? side >= along * ranges.gapSlope()
                : move == Move.FAN && side >= ranges.get(MountedRanges.Key.FAN_CHANNEL_HALF_WIDTH) && side <= along * ranges.fanSlope();
    }

    static boolean hits(Move move, int tick, Vec3 center, Vec3 forward, Vec3 previous, Vec3 feet,
                        double halfWidth, MountedRanges ranges) {
        if (!special(move) || tick < launch(move) || tick > finish(move)) return false;
        double speed = move == Move.UNDERTOW ? -SPEED : SPEED;
        double r = radius(move, tick) - speed;
        double x0 = previous.x - center.x, z0 = previous.z - center.z;
        double x1 = feet.x - center.x, z1 = feet.z - center.z;
        double along0 = forward.x * x0 + forward.z * z0, along1 = forward.x * x1 + forward.z * z1;
        double side0 = forward.z * x0 - forward.x * z0, side1 = forward.z * x1 - forward.x * z1;

        // Clip each wing against its half-planes before intersecting the moving annulus.
        // The channel uses foot centers. Expanding its edges by body width would close it for large mobs.
        for (int sign = -1; sign <= 1; sign += 2) {
            double from = tick == launch(move) ? 1 : 0;
            double to = 1;
            double a = sign * side0 - (move == Move.UNDERTOW ? along0 * ranges.gapSlope() : ranges.get(MountedRanges.Key.FAN_CHANNEL_HALF_WIDTH));
            double b = sign * side1 - (move == Move.UNDERTOW ? along1 * ranges.gapSlope() : ranges.get(MountedRanges.Key.FAN_CHANNEL_HALF_WIDTH));
            if (a < 0 && b < 0) continue;
            if (a < 0) from = Math.max(from, a / (a - b));
            if (b < 0) to = Math.min(to, a / (a - b));
            if (move == Move.FAN) {
                a = along0 * ranges.fanSlope() - sign * side0;
                b = along1 * ranges.fanSlope() - sign * side1;
                if (a < 0 && b < 0) continue;
                if (a < 0) from = Math.max(from, a / (a - b));
                if (b < 0) to = Math.min(to, a / (a - b));
            }
            if (MountedPattern.bandHits(center, previous, feet, halfWidth, r, speed, from, to, ranges, move)) return true;
        }
        return false;
    }
}
