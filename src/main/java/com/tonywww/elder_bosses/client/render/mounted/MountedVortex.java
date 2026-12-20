package com.tonywww.elder_bosses.client.render.mounted;

import static com.tonywww.elder_bosses.arena.MountedScale.SCALE;

import com.tonywww.elder_bosses.combat.mounted.FrostWave;
import com.tonywww.elder_bosses.combat.mounted.MountedRanges.Key;
import com.tonywww.elder_bosses.combat.mounted.MountedPattern.Move;
import com.tonywww.elder_bosses.combat.mounted.MountedTrialEntity;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** B600's airborne relays are harmless. FrostWave owns the ignition and returning lip. */
final class MountedVortex {
    private static final int STREAMS = 24;
    private static final float TURN = 145 * Mth.DEG_TO_RAD;
    private static final double RADIUS = FrostWave.radius(Move.UNDERTOW, FrostWave.launch(Move.UNDERTOW));

    private MountedVortex() {}

    static void draw(TrialGroundEffects fx, MountedFields field, float age, Vec3 forward, Vec3 arena, int budget) {
        float yaw = (float) Math.atan2(forward.x, forward.z);
        float gap = (float) field.ranges.angle(Key.UNDERTOW_GAP_HALF_ANGLE);
        int count = Math.min(STREAMS, budget * 2);
        int steps = Math.min(12, 3 + budget / 2);
        for (int i = 0; i < count; i++) {
            float f = (i + .5F) / count;
            float seed = i * 2.39996F;
            float initial = yaw + Mth.TWO_PI * f - TURN;
            // Spread the landings around the playable sector, leaving the telegraphed exit dry.
            float target = yaw + Mth.TWO_PI * f + gap * (1 - 2*f);
            double dx = RADIUS * Mth.sin(target), dz = RADIUS * Mth.cos(target);
            double floor = inArena(arena, dx, dz) ? field.ground(dx, dz) : Double.NaN;
            if (age >= FrostWave.VORTEX_FLIGHT) {
                if (Double.isFinite(floor)) ignition(fx, dx, dz, floor, age - FrostWave.VORTEX_FLIGHT, seed);
                continue;
            }
            if (!Double.isFinite(floor)) floor = 0;
            double size = SCALE * (.33 + .06 * Mth.sin(seed));
            if (age < 0) {
                // Sludge winds up from the pool towards the rider's hands.
                float rise = Mth.clamp((age + 16) / 16, 0, 1);
                float a = initial - 3.6F * (1 - rise);
                double radius = SCALE * (2.6 - 1.5 * rise);
                double h = .1 + rise * (2.45 * SCALE - field.surfaceRise);
                double x = radius * Mth.sin(a), z = radius * Mth.cos(a);
                fx.block(x, h, z, size, size * 1.38, 0x262439, rise * .95);
                fx.block(x, h + .7 * size, z, size * .57, size * .24, 0x77a6fb, rise * .94);
                continue;
            }

            // Evaluate a short history in spell time. No particle entities or frame-to-frame state.
            double x = 0, y = 0, z = 0, sx = 0, sz = 0, width = 0;
            for (int j = 0; j <= steps; j++) {
                float u = (float) j / steps;
                float p = (age - (1 - u) * (6 + Mth.sin(seed))) / FrostWave.VORTEX_FLIGHT;
                if (p < 0) continue;
                float a = initial + (target - initial) * p * (2 - p);
                double radial = Mth.lerp(p, 1.1 * SCALE, RADIUS);
                double sin = Mth.sin(a), cos = Mth.cos(a);
                double nx = radial * sin, nz = radial * cos;
                if (!inArena(arena, nx, nz)) {
                    width = 0;
                    continue;
                }
                double ny = Mth.lerp(p, 2.45 * SCALE - field.surfaceRise, floor + .1)
                        + SCALE * (20 + 3 * Mth.sin(seed)) * p * (1 - p);
                double w = size * (.12 + u * .78);
                double ax = w * cos, az = -w * sin;
                if (width > 0) {
                    int alpha = (int) (205 * u) << 24;
                    int black = alpha | 0x171529, blue = alpha | 0x514f86;
                    // Two crossing strips remain legible from above and underneath.
                    fx.point(x - sx, y, z - sz, black);
                    fx.point(x + sx, y, z + sz, blue);
                    fx.point(nx + ax, ny, nz + az, blue);
                    fx.point(nx - ax, ny, nz - az, black);
                    fx.point(x, y - width, z, black);
                    fx.point(x, y + width, z, blue);
                    fx.point(nx, ny + w, nz, blue);
                    fx.point(nx, ny - w, nz, black);
                }
                if (j == steps) {
                    fx.block(nx, ny, nz, w * 1.8, w * 1.5, 0x33314e, .98);
                    fx.block(nx, ny + w * .8, nz, w, w * .26, 0x92cfff, .96);
                } else if ((j + i) % 3 == 1) {
                    fx.block(nx + ax, ny - w, nz + az, w * .75, w * .66, 0x809cec, u * .87);
                }
                x = nx; y = ny; z = nz; sx = ax; sz = az; width = w;
            }
        }
    }

    private static boolean inArena(Vec3 arena, double x, double z) {
        double dx = x - arena.x, dz = z - arena.z;
        return dx * dx + dz * dz <= MountedTrialEntity.ARENA_RADIUS * MountedTrialEntity.ARENA_RADIUS;
    }

    private static void ignition(TrialGroundEffects fx, double x, double z, double y, float age, float seed) {
        double p = age / 8;
        double h = SCALE * (.35 + .9 * (1 + .25 * Mth.sin(seed)) * 4 * p * (1 - p));
        double w = SCALE * (.68 - .46 * p);
        double fade = (1 - p) * (1 - p);
        fx.block(x, y + h * .46, z, w, h, 0x3355f4, .85 * fade);
        fx.block(x, y + h, z, w * .56, .42 * h, 0x90eaff, fade);
        fx.block(x, y + .17, z, 1.4 * w, .34, 0xe2fdff, fade);
    }
}
