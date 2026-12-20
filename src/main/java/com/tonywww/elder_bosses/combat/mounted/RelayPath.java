package com.tonywww.elder_bosses.combat.mounted;

import static com.tonywww.elder_bosses.arena.MountedScale.distance;

import java.util.Arrays;
import net.minecraft.world.phys.Vec3;

/** World-space path shared by the thrown cleaver, ground markings and contact checks. */
public final class RelayPath {
    public static final int LAUNCH = 22;
    public static final int ARRIVE = 42;
    public static final int RETURN = 54;
    public static final int CATCH = 74;
    /** Physical wheel size for the mesh and wall clearance, independent of its damage radius. */
    public static final double RADIUS = distance(0.9);

    static final int SAMPLES = CATCH - LAUNCH + 1;
    static final byte[] FLAT = new byte[0];

    private RelayPath() {}

    /** World-space distance from the rider to the wheel at release and catch. */
    public static double lead(double length) {
        return Math.min(0.25 * length, distance(1.4));
    }

    /** Back away on a shallow arc while the wheel is out. Both hand-offs are stationary. */
    static Vec3 rider(Vec3 origin, Vec3 catchPoint, Vec3 facing, float tick) {
        if (tick <= LAUNCH || origin.equals(catchPoint)) return origin;
        if (tick >= RETURN) return catchPoint;
        double t = (tick - LAUNCH) / (double) (RETURN - LAUNCH);
        t *= t * (3 - 2 * t);
        double bend = catchPoint.subtract(origin).horizontalDistance() * 0.4 * t * (1 - t);
        return origin.lerp(catchPoint, t).subtract(facing.scale(bend));
    }

    /** Both anchors are locked feet positions. The two arcs meet at rest at each end. */
    public static Vec3 position(Vec3 center, Vec3 aim, float tick) {
        boolean returning = tick >= RETURN;
        double t = returning ? (CATCH - tick) / (double) (CATCH - RETURN)
                : (tick - LAUNCH) / (double) (ARRIVE - LAUNCH);
        t = Math.max(0, Math.min(1, t));
        t *= t * (3 - 2 * t);
        double dx = aim.x - center.x, dz = aim.z - center.z;
        double length = Math.hypot(dx, dz);
        double lead = length > 0 ? lead(length) / length : 0;
        double arc = 4 * t * (1 - t);
        double bend = Math.min(0.125, distance(2.5) / Math.max(length, 1)) * arc * (returning ? -1 : 1);
        Vec3 ready = center.add(dx * lead, 0, dz * lead);
        return ready.lerp(aim, t).add(dz * bend, distance(1.2 + 0.15 * arc), -dx * bend);
    }

    /** Heights are locked with the attack in 1/32-block increments, including for late trackers. */
    static Vec3 position(Vec3 launch, Vec3 catchPoint, Vec3 aim, float tick, byte[] lift) {
        Vec3 raw = position(tick < RETURN ? launch : catchPoint, aim, tick);
        if (lift.length != SAMPLES) return raw;
        float index = Math.max(0, Math.min(CATCH - LAUNCH, tick - LAUNCH));
        int i = Math.min((int) index, SAMPLES - 2);
        return raw.add(0, (lift[i] + (index - i) * (lift[i + 1] - lift[i])) / 32.0, 0);
    }

    /** Tick n sweeps the interval from n - 1 to n. The hovering wheel is harmless. */
    public static boolean active(int tick) {
        return (tick > LAUNCH && tick <= ARRIVE) || (tick > RETURN && tick <= CATCH);
    }

    /** Sweep a sphere against the player's moving box in the player's reference frame. */
    public static boolean hits(Vec3 from, Vec3 to, Vec3 previousFeet, Vec3 feet,
                               double bodyWidth, double bodyHeight, double radius) {
        double w = bodyWidth * 0.5, h = bodyHeight * 0.5;
        double x = from.x - previousFeet.x, y = from.y - previousFeet.y - h, z = from.z - previousFeet.z;
        double vx = to.x - feet.x - x, vy = to.y - feet.y - h - y, vz = to.z - feet.z - z;
        if (separated(x, vx, w, radius) || separated(y, vy, h, radius) || separated(z, vz, w, radius)) return false;

        // Crossing a face changes which axes contribute to distance. Within each
        // interval squared distance is quadratic, including near edges and corners.
        double[] cuts = new double[8];
        cuts[1] = 1;
        int count = split(cuts, 2, x, vx, w);
        count = split(cuts, count, y, vy, h);
        count = split(cuts, count, z, vz, w);
        Arrays.sort(cuts, 0, count);
        for (int i = 1; i < count; i++) {
            double half = (cuts[i] - cuts[i - 1]) * 0.5;
            if (half == 0) continue;
            double mid = cuts[i - 1] + half;
            double ox = outside(x + vx * mid, w), oy = outside(y + vy * mid, h), oz = outside(z + vz * mid, w);
            double sx = ox == 0 ? 0 : vx, sy = oy == 0 ? 0 : vy, sz = oz == 0 ? 0 : vz;
            double speedSq = sx * sx + sy * sy + sz * sz;
            if (speedSq > 0) {
                double t = Math.max(-half, Math.min(half, -(ox * sx + oy * sy + oz * sz) / speedSq));
                ox += sx * t;
                oy += sy * t;
                oz += sz * t;
            }
            if (ox * ox + oy * oy + oz * oz <= radius * radius) return true;
        }
        return false;
    }

    private static boolean separated(double p, double v, double extent, double radius) {
        return Math.min(p, p + v) > extent + radius || Math.max(p, p + v) < -extent - radius;
    }

    private static int split(double[] cuts, int count, double p, double v, double extent) {
        if (v == 0) return count;
        double a = (-extent - p) / v, b = (extent - p) / v;
        if (a > 0 && a < 1) cuts[count++] = a;
        if (b > 0 && b < 1) cuts[count++] = b;
        return count;
    }

    private static double outside(double p, double extent) {
        return p - Math.max(-extent, Math.min(extent, p));
    }
}
