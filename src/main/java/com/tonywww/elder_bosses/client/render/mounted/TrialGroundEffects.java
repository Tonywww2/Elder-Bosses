package com.tonywww.elder_bosses.client.render.mounted;

import static com.tonywww.elder_bosses.arena.MountedScale.SCALE;

import com.tonywww.elder_bosses.combat.mounted.FrostWave;
import com.tonywww.elder_bosses.combat.mounted.MountedPattern;
import com.tonywww.elder_bosses.combat.mounted.MountedPattern.Move;
import com.tonywww.elder_bosses.combat.mounted.MountedTechnique;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Procedural impacts and sludge. Everything is reconstructed from the current action clock. */
final class TrialGroundEffects {
    private static final int[] BOX = {2, 3, 7, 6, 0, 2, 6, 4, 1, 5, 7, 3,
            4, 6, 7, 5, 0, 1, 3, 2, 0, 4, 5, 1};
    private static final int FOAM = 0xe8e7e2;
    private static final int FROST = 0x9bc7ff;
    private static final int MUD = 0x302e4e;
    private static final int SILT = 0x585675;
    private final MountedFields field;
    private final double offset;
    private int droplets;

    TrialGroundEffects(MountedFields field, double offset, int detail) {
        this.field = field;
        this.offset = offset;
        this.droplets = detail;
    }

    /** The leading glob reaches the clipped endpoint on the first tick of full-line damage. */
    void spit(Vec3 forward, Vec3 end, TrialTechniquePose pose, float tick, float age, int duration) {
        double reach = end.horizontalDistance();
        var source = MountedAnimation.sample("SPIT", tick);
        double nose = 16 * 1.48 * (1 + 0.035 * pose.nozzle);
        double muzzle, height, lateral = 0;
        if (source != null) {
            var neck = MountedAnimation.Joint.NECK;
            Vector3f lip = new Vector3f(0, 4, (float) nose).rotate(source.rot(neck)).add(source.pos(neck));
            muzzle = lip.z * SCALE / 16;
            lateral = lip.x * SCALE / 16;
            height = lip.y * SCALE / 16;
        } else {
            float dip = pose.neck + 18.75F * pose.nozzle;
            float pitch = Math.max(-5, dip) * Mth.DEG_TO_RAD;
            double slide = Mth.clamp((-5 - dip) * 0.16, 0, 4);
            muzzle = (15 + slide + nose * Mth.cos(pitch) + 4 * Mth.sin(pitch)) * SCALE / 16;
            height = age >= 0 ? MountedTechnique.SPIT_HEIGHT
                    : (29 - 7 * pose.crouch + 4 * Mth.cos(pitch) - nose * Mth.sin(pitch)) * SCALE / 16;
        }
        muzzle = Math.min(muzzle, reach - 0.025);
        double traveled = (reach - muzzle) * Mth.clamp((age + 5) / 5.0, 0, 1);
        double fade = Mth.clamp(duration - age, 0.25, 1) * (age < 0 ? 0.64 : 1);
        // The taller steed still fires at player height. Sample the descending section
        // more densely so adjacent cubes touch even near the steepest part of the bend.
        double bend = Math.min(2, traveled);
        double step = .34 * SCALE;
        double drop = Math.abs(height - MountedTechnique.SPIT_HEIGHT) * smooth(bend * .5);
        int neckParts = Math.max(1, (int) Math.ceil(Math.max(bend, 2 * drop) / step));
        int parts = neckParts + (int) Math.ceil((traveled - bend) / step);
        for (int i = 0; i <= parts; i++) {
            double along = muzzle + (i <= neckParts ? bend * i / neckParts
                    : bend + (traveled - bend) * (i - neckParts) / (parts - neckParts));
            double p = (along - muzzle) / (reach - muzzle);
            double ripple = Mth.sin((float) (along * 4.2 / SCALE - age * 1.9));
            // Keep the animated origin, converging to the damage line within the first two blocks.
            double aim = source == null ? p : smooth(Math.max(p, (along - muzzle) * .5));
            double side = ripple * 0.065 * p + lateral * (1 - aim);
            double x = forward.x * along + forward.z * side;
            double z = forward.z * along - forward.x * side;
            double y = Mth.lerp(aim, height, MountedTechnique.SPIT_HEIGHT) + 1.9 * p * (1 - p) - 0.91 * p * p;
            double width = (i == parts ? 0.53 : 0.40 + 0.08 * ripple) * fade * SCALE;
            y -= field.surfaceRise;
            block(x, y, z, width, width * 0.78, i == parts ? SILT : MUD, 0.94);
            if (i % 3 == 1 && droplets > 0) {
                droplets--;
                block(x + forward.z * side * 3, y + width * 0.40, z - forward.x * side * 3,
                        width * 0.37, width * 0.21, 0x9ea6ca, fade * 0.83);
            }
        }
    }

    void dive(Vec3 at, float phase) {
        ripple(at, 1.52 * smooth((12 - phase) / 8), 0.76 * smooth((phase - 4) / 2), 0x807cad);
    }

    void separation(Move move, float tick, float phase, Vec3 forward) {
        // Match the two hoof cues at 32/35 and 64/66. The return begins after the short-chain cut.
        emergence(forward, phase, 32, 35, 38);
        if (move == Move.SPLIT) emergence(forward, phase, 64, 66, 67);
        emergence(forward, phase, 92, 94, 95);
        // Keep the first pit closing smoothly across SHORT_SPLIT's jump from phase 63 to 92.
        if (tick >= 62 && tick < 68) sink(forward, 0, tick - 62);
        if (move == Move.SPLIT && phase >= 90 && phase < 96) sink(forward, 1, phase - 90);
        // Use the actual actor paths. Do not draw a bridge across the skipped reverse roll.
        for (int i = 0; i < 4 && droplets > 0; i++) {
            int birth = (int) phase - 2 * i;
            boolean horse = MountedPattern.charging(birth);
            if (horse && move == Move.SHORT_SPLIT && birth >= 78) continue;
            if (!horse && !(birth >= 37 && birth < 48 || move == Move.SPLIT && birth >= 65 && birth < 76
                    || birth >= 93 && birth < 100)) continue;
            Vec3 at = horse ? MountedPattern.horse(Vec3.ZERO, forward, birth)
                    : MountedPattern.rider(Vec3.ZERO, Vec3.ZERO, forward, move, birth);
            Vec3 before = horse ? MountedPattern.horse(Vec3.ZERO, forward, birth - 1)
                    : MountedPattern.rider(Vec3.ZERO, Vec3.ZERO, forward, move, birth - 1);
            wake(at, at.subtract(before).normalize(), phase - birth, horse ? 0.75 : 1.1);
        }
    }

    private void sink(Vec3 forward, int lane, float age) {
        Vec3 at = MountedPattern.laneEnd(Vec3.ZERO, forward, lane);
        ripple(at, 1.27 * (1 - smooth(age / 6)), 0.61 * (1 - age / 6), SILT);
    }

    private void emergence(Vec3 forward, float phase, int first, int second, int start) {
        if (phase < first || phase >= start + 2) return;
        Vec3 at = MountedPattern.horse(Vec3.ZERO, forward, start);
        double wet = smooth(phase - first) * smooth((start + 2 - phase) / 2);
        ripple(at, 1.33 - smooth((phase - first) / (start + 1 - first)), wet * 0.76, 0x9c99c3);
        for (int i = 0; i < 2; i++) {
            int birth = i == 0 ? first : second;
            double p = (phase - birth) / (start + i + 1 - birth);
            if (p <= 0 || p >= 1) continue;
            double x = at.x + SCALE * (i == 0 ? -0.26 : 0.24), z = at.z + SCALE * (i == 0 ? 0.12 : -0.15);
            double y = field.ground(x, z);
            if (!Double.isFinite(y)) continue;
            double swell = 4 * p * (1 - p);
            double w = (i == 0 ? 0.29 : 0.22) * swell * SCALE;
            block(x, y + 0.06 + 0.23 * swell * SCALE, z, w, w * 0.86, FOAM, Math.min(1, 2 * swell));
        }
    }

    void vortex(float tick, Vec3 forward, Vec3 arena, int detail) {
        float age = tick - FrostWave.VORTEX_RELEASE;
        if (age < 3) {
            double strength = smooth((age + 16) / 8) * smooth((3 - age) / 4);
            pool(1.7 + strength, tick, strength);
            ripple(Vec3.ZERO, 1.4 + 1.8 * smooth(-age / 16), strength * .78, 0x638bea);
        }
        MountedVortex.draw(this, field, age, forward, arena, detail);
    }

    /** A heavy impact lifts a broken crown, followed by separate, falling drops. */
    void erupt(Vec3 at, float age, double force) {
        if (age < 0 || age >= 8) return;
        ripple(at, force * (.4 + age * .27), .8 * (1 - age / 8), 0x9995b6);
        int lobes = Math.min(droplets / 2, 8);
        for (int i = 0; i < lobes; i++) {
            float a = i * Mth.TWO_PI / lobes + .27F;
            crest(at, Mth.sin(a), Mth.cos(a), age, force * (.8 + .15 * (i % 3)));
        }
        impact(at, age, force);
    }

    void slam(Vec3 a, Vec3 b, float age, double force) {
        if (age < 0 || age >= 8) return;
        Vec3 axis = b.subtract(a).normalize();
        // The flat of the blade displaces two banks of sludge outwards along the cut.
        for (int i = 0; i < 5 && droplets >= 2; i++) {
            Vec3 at = a.lerp(b, .22 + i * .18);
            for (int sign = -1; sign <= 1; sign += 2) {
                crest(at, sign * axis.z, -sign * axis.x, age - i * .42F,
                        force * (.64 + .13 * i));
            }
        }
        impact(a.lerp(b, .52), age, force);
        impact(b, age - 1, .9);
    }

    void furrow(Move move, Vec3 aim, Vec3 forward, float t, MountedTechnique.Strike first) {
        int newest = Math.min((int) t, first.end() - 1);
        for (int i = newest; i >= first.start() && t - i < 7 && droplets > 0; i--) {
            Vec3 at = MountedTechnique.position(move, Vec3.ZERO, aim, i);
            Vec3 prev = MountedTechnique.position(move, Vec3.ZERO, aim, i - 1);
            Vec3 delta = at.subtract(prev);
            if (delta.horizontalDistanceSqr() < .01) continue;
            wake(at, delta.normalize(), t - i, move == Move.RUSH_THROW ? .68 : .84);
        }
        if (move == Move.CLOSE_GLIDE) {
            Vec3 hit = MountedTechnique.position(move, Vec3.ZERO, aim, first.start() + 2);
            impact(hit.add(forward.scale(1.4 * SCALE)), t - first.start() - 2, .83);
        }
    }

    private void wake(Vec3 at, Vec3 dir, float age, double force) {
        for (int sign = -1; sign <= 1; sign += 2) {
            double dx = sign * dir.z, dz = -sign * dir.x;
            crest(at.add(dx * .55 * SCALE, 0, dz * .55 * SCALE),
                    dx * .93 - dir.x * .36, dz * .93 - dir.z * .36, age, force);
        }
    }

    /** One pixel-edged sheet peels outward, breaks off at its apex and sinks back into the floor. */
    private void crest(Vec3 at, double dx, double dz, float age, double force) {
        if (age < 0 || age >= 7 || droplets <= 0) return;
        double scale = force * SCALE;
        double p = age / 7, r = scale * (.3 + 1.7 * p);
        double x = at.x + dx * r, z = at.z + dz * r;
        double y = field.ground(x, z);
        if (!Double.isFinite(y)) return;
        droplets--;
        double h = scale * 3.9 * p * (1 - p);
        double w = scale * (.44 - .25 * p);
        double a = Math.min(1, (1 - p) * 3);
        if (p < .72) {
            double sx = -dz * w, sz = dx * w;
            double bx = x - dx * r * .58, bz = z - dz * r * .58;
            int bottom = color(0x171526, a * .9), top = color(0x625e86, a);
            point(bx - sx, y + .02, bz - sz, bottom);
            point(bx + sx, y + .02, bz + sz, bottom);
            point(x + sx, y + h * .78, z + sz, top);
            point(x - sx, y + h * .78, z - sz, top);
        }
        block(x, y + .06 + h * .8, z, w, .72 * w, 0x474261, .98 * a);
        block(x + dx*w, y + h + w * .64, z + dz*w, .42*w, .53*w, 0xb2b1cf, .92 * a);
    }

    /** Broken surface reflection. Its inward travel is distinct from the expanding wave lip. */
    private void ripple(Vec3 at, double radius, double opacity, int rgb) {
        if (radius < 0.08 || opacity < 0.01) return;
        radius *= SCALE;
        int bright = color(rgb, opacity), dark = color(MUD, opacity * 0.15);
        for (int i = 0; i < 24; i++) {
            if (i % 4 == 3) continue;
            float a = i * Mth.TWO_PI / 24, b = (i + 1) * Mth.TWO_PI / 24;
            double x = radius * Mth.sin(a), z = radius * Mth.cos(a);
            double u = radius * Mth.sin(b), v = radius * Mth.cos(b);
            double h = 0.032 - offset;
            field.band(at.x + x, at.z + z, at.x + u, at.z + v,
                    at.x + .84*u, at.z + .84*v, at.x + .84*x, at.z + .84*z, h, h, dark, bright);
        }
    }

    /** Drops follow short parabolas from the contact surface, disappearing on the next tread. */
    void impact(Vec3 at, float age, double scale) {
        if (age < 0 || age >= 8) return;
        scale *= SCALE;
        double base = field.ground(at.x, at.z);
        if (!Double.isFinite(base)) return;
        for (int i = 0; i < 9 && droplets > 0; i++) {
            float a = i * 2.4F;
            double r = scale * (0.18 + (0.12 + (i % 3) * 0.045) * age);
            double x = at.x + r * Mth.sin(a), z = at.z + r * Mth.cos(a);
            double y = base + 0.09 + scale * age * (0.20 + (i % 4) * 0.043 - 0.04 * age);
            double ground = field.ground(x, z);
            if (!Double.isFinite(ground) || y < ground) continue;
            double w = scale * (0.07 + 0.025 * (i % 4));
            int tint = i % 3 == 0 ? FOAM : i % 3 == 1 ? MUD : SILT;
            double stretch = 1 + Math.abs(age - 3) * 0.35;
            block(x, y, z, w, w * stretch, tint, Math.min(1, (8 - age) * 0.36));
            droplets--;
        }
    }

    void lift(float t) {
        double lift = smooth((t - 4) / 40) * smooth((124 - t) / 32);
        double wet = smooth(t / 12) * smooth((124 - t) / 18);
        pool(1.15 + lift * 0.73, t, wet);
        for (int i = 0; i < 3; i++) impact(Vec3.ZERO, t - MountedPattern.waveStart(i), 0.73);
        for (int i = 0; i < 12 && droplets > 0; i++) {
            float p = (t / 26 + i * 0.618F) % 1;
            float angle = i * 2.4F + p * 2;
            double r = SCALE * (1.09 + 0.5 * (1 - p));
            double x = Mth.sin(angle) * r, z = Mth.cos(angle) * r;
            double y = field.ground(x, z);
            if (!Double.isFinite(y)) continue;
            double w = SCALE * (0.065 + (i % 3) * 0.028);
            block(x, y + 0.10 + SCALE * p * (0.5 + 3.75 * lift), z, w, w * (1 + 0.88 * lift),
                    i % 4 == 0 ? FOAM : i % 2 == 0 ? FROST : SILT, wet * 3.4 * p * (1 - p));
            droplets--;
        }
    }

    void defeat(float t) {
        // The mount sinks first, then the rider. The last flecks cool as the pool draws in.
        double wet = smooth(t / 10) * smooth((68 - t) / 15);
        double drain = smooth((67 - t) / 22);
        pool((1.1 + 1.52 * smooth((t - 10) / 28)) * drain, t, wet);
        if (t > 42) ripple(Vec3.ZERO, 2.5 * drain, wet * 0.73, 0x9c99c3);
        for (int i = 0; i < 15 && droplets > 0; i++) {
            double p = (t - 10 - (i * 13 % 34)) / 21;
            if (p <= 0 || p >= 1) continue;
            float angle = i * 2.4F + (float) p;
            double r = SCALE * (1.04 + 0.23 * (i % 5)) * (1 - p * p);
            double x = Mth.sin(angle) * r, z = Mth.cos(angle) * r;
            double y = field.ground(x, z);
            if (!Double.isFinite(y)) continue;
            double w = SCALE * (0.08 + (i % 4) * 0.026);
            block(x, y + 0.08 + SCALE * (1 - p * p) * (0.65 + (i % 6) * 0.31), z,
                    w, w, i % 4 == 1 ? FOAM : SILT, 3.2 * p * (1 - p));
            droplets--;
        }
    }

    /** Asymmetric, dark fill with feathered edges, kept separate from bright attack outlines. */
    private void pool(double radius, float time, double opacity) {
        if (radius < 0.05 || opacity < 0.01) return;
        radius *= SCALE;
        int center = color(0x201f36, opacity * 0.85), edge = color(0x504774, opacity * 0.04);
        double x = 0, z = radius * lobe(0, time);
        int steps = (int) Math.ceil(radius * 2);
        for (int i = 1; i <= 32; i++) {
            float a = (float) (i * Math.PI / 16);
            double r = radius * lobe(a, time);
            double nx = r * Mth.sin(a), nz = r * Mth.cos(a);
            for (int j = 0; j < steps; j++) {
                double lo = (double) j / steps, hi = (double) (j + 1) / steps;
                double h = 0.024 - offset;
                int outer = j == steps - 1 ? edge : center;
                field.band(nx * lo, nz * lo, x * lo, z * lo,
                        x * hi, z * hi, nx * hi, nz * hi, h, h, center, outer);
            }
            x = nx;
            z = nz;
        }
    }

    private static double lobe(float angle, float t) {
        return 0.95 + 0.09 * Mth.sin(3 * angle - t * 0.14F) + 0.065 * Mth.sin(7 * angle + t * 0.08F);
    }

    void block(double x, double y, double z, double width, double height, int rgb, double opacity) {
        if (opacity < 0.01) return;
        int top = color(rgb, opacity);
        int shade = color((rgb & 0xfefefe) >>> 1, opacity);
        for (int corner : BOX) {
            point(x + ((corner & 1) - 0.5) * width, y + ((corner & 2) - 1) * height * 0.5,
                    z + ((corner & 4) - 2) * width * 0.25, (corner & 2) != 0 ? top : shade);
        }
    }

    private static int color(int rgb, double opacity) {
        return (int) Math.round(opacity * 255) << 24 | rgb;
    }

    private static double smooth(double t) {
        t = Mth.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }

    void point(double x, double y, double z, int argb) {
        // Physical effects stay in actor space even if the indicator offset is customized.
        field.vertex(x, y - offset, z, argb);
    }
}
