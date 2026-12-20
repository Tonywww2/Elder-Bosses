package com.tonywww.elder_bosses.client.render.mounted;

import static com.tonywww.elder_bosses.arena.MountedScale.SCALE;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.tonywww.elder_bosses.client.vfx.ClientShaderWorldPass;
import com.tonywww.elder_bosses.client.vfx.ConsortSourceShader;
import com.tonywww.elder_bosses.combat.mounted.MountedPattern;
import com.tonywww.elder_bosses.combat.mounted.MountedRanges.Key;
import com.tonywww.elder_bosses.combat.mounted.MountedPattern.Move;
import com.tonywww.elder_bosses.combat.mounted.MountedTechnique;
import com.tonywww.elder_bosses.combat.mounted.MountedTrialEntity;
import com.tonywww.elder_bosses.combat.mounted.RelayPath;
import com.tonywww.elder_bosses.combat.mounted.TrialSurface;
import com.tonywww.elder_bosses.platforms.client.PlatformVertexConsumer;
import com.tonywww.elder_bosses.platforms.config.ElderBossesCommonConfig;
import java.util.ArrayDeque;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Short world-space traces from the final model matrices, including the detached steed and thrown blade. */
final class MountedMotion {
    private static final WeakHashMap<Entity, History> HISTORIES = new WeakHashMap<>();
    private static final int LIFE = 5;
    private static final int SPRAY_LIFE = 6;
    // Cutting edge in the cleaver's XY plane, from its belly to both horns.
    private static final int[] RIM = {-25,0, -24,9, -24,-9, -22,13, -22,-13, -17,20, -17,-20, -9,24, -9,-24};
    private static final double MAX_STEP_SQ = 16 * SCALE * SCALE;
    private static final class History {
        final ArrayDeque<Edge> edges = new ArrayDeque<>();
        final ArrayDeque<Cut> cuts = new ArrayDeque<>();
        final Splash[] foam = new Splash[2];
        final boolean[] grounded = new boolean[2];
        double last = -1;
        Vec3 root;
        Move move;
        float tick;
        int stroke;
    }
    private record Edge(Vec3 tip, Vec3 lip, Vec3 depth, Vec3 tooth, Vec3 ridge, double time, double arc) {}
    private record Splash(Vec3 at, double time, float speed) {}
    private record Cut(Vec3 at, double dx, double dz, double time, double force) {}

    private final Entity actor;
    private final History history;
    private final Vec3 origin;
    private final double now;
    private final double rise;
    private final boolean ghost, sampling;
    private final int detail;
    private final PoseStack.Pose pose;
    private Matrix4f inverse, local;
    private Vector3f scratch;
    private VertexConsumer out;

    static MountedMotion prepare(Entity actor, PoseStack stack, float partial) {
        var cfg = ElderBossesCommonConfig.VALUES.skillVfx();
        if (!actor.isAlive() || !cfg.enabled() || cfg.particleBudgetPerBossPerTick() <= 0
                || ClientShaderWorldPass.renderingShadow()) return null;
        Vec3 eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        double range = cfg.renderDistance();
        Vec3 origin = new Vec3(Mth.lerp(partial, actor.xOld, actor.getX()), Mth.lerp(partial, actor.yOld, actor.getY()),
                Mth.lerp(partial, actor.zOld, actor.getZ()));
        Move move = null;
        float tick = 0;
        boolean ghost = false;
        Vec3 point = origin;
        if (actor instanceof MountedTrialEntity knight) {
            move = knight.moveKind();
            if (move == Move.DORMANT || move == Move.LEASH) return null;
            tick = knight.moveTick(partial);
            ghost = knight.ghostPhase();
            if (move == Move.RELAY) point = knight.relayPosition(tick);
        }
        double distance = eye.distanceToSqr(point);
        if (distance > range * range) return null;
        double rise = actor instanceof MountedTrialEntity knight ? MountedMire.surfaceRise(knight, partial)
                : MountedMire.detachedRise(actor, origin, partial);
        return new MountedMotion(actor, origin, stack.last(), actor.level().getGameTime() + (double) partial,
                move, tick, ghost, distance > 32 * 32 ? 1 : cfg.particleBudgetPerBossPerTick(), rise);
    }

    private MountedMotion(Entity actor, Vec3 origin, PoseStack.Pose pose, double now, Move move,
                          float tick, boolean ghost, int detail, double rise) {
        this.actor = actor;
        this.origin = origin;
        this.pose = pose;
        this.now = now;
        this.ghost = ghost;
        this.detail = detail;
        this.rise = rise;
        history = HISTORIES.computeIfAbsent(actor, unused -> new History());
        boolean gap = now < history.last || now - history.last > 2
                || history.root != null && history.root.distanceToSqr(origin) > MAX_STEP_SQ;
        history.root = origin;
        if (gap) {
            history.foam[0] = history.foam[1] = null;
            history.grounded[0] = history.grounded[1] = false;
        }
        int stroke = stroke(move, tick);
        if (gap || history.move != move || tick < history.tick || stroke != 0 && history.stroke != stroke
                || (move == Move.RELAY || move == Move.RUSH_THROW) && stroke == 0) {
            history.edges.clear();
            history.cuts.clear();
        }
        history.last = now;
        history.tick = tick;
        history.move = move;
        history.stroke = stroke;
        while (!history.edges.isEmpty() && now - history.edges.getFirst().time >= LIFE) history.edges.removeFirst();
        while (!history.cuts.isEmpty() && now - history.cuts.getLast().time >= SPRAY_LIFE) history.cuts.removeLast();
        sampling = stroke != 0 && (history.edges.isEmpty()
                || now - history.edges.getLast().time >= (detail < 4 ? .5 : .24));
    }

    /** Distinguish consecutive strokes to avoid connecting lines through recovery and interruptions. */
    private static int stroke(Move move, float tick) {
        if (move == null || move == Move.SPIT || move == Move.STOMP) return 0;
        if (move == Move.RELAY) {
            if (tick >= RelayPath.LAUNCH && tick < RelayPath.ARRIVE) return 1;
            return tick >= RelayPath.RETURN && tick < RelayPath.CATCH ? 2 : 0;
        }
        if (MountedPattern.split(move)) {
            float t = MountedPattern.phase(move, tick);
            if (t >= 22 && t <= 28) return 1;
            if (t >= 36 && t <= 48) return 2;
            if (t >= 64 && t <= 76) return 3;
            return t >= 98 && t <= 106 ? 4 : 0;
        }
        var hit = MountedTechnique.strike(move, (int) tick);
        return hit != null && !hit.hoof() && tick >= hit.start() - 3 ? 1 + hit.segment() : 0;
    }

    // Cancel the camera transform before storing world positions. Skip the inverse on idle frames.
    private void localFrame(PoseStack poses) {
        if (inverse == null) {
            inverse = new Matrix4f(pose.pose()).invert();
            local = new Matrix4f();
            scratch = new Vector3f();
        }
        inverse.mul(poses.last().pose(), local);
    }

    private Vec3 point(float x, float y) {
        return point(x, y, 0);
    }

    private Vec3 point(float x, float y, float z) {
        local.transformPosition(x / 16, y / 16, z / 16, scratch);
        return origin.add(scratch.x, scratch.y, scratch.z);
    }

    void blade(PoseStack poses) {
        if (!sampling) return;
        localFrame(poses);
        Vec3 tip = point(-25, 0);
        Edge previous = history.edges.peekLast();
        if (previous != null && previous.time == now) return;
        // A fast whirl can exceed the ordinary teleport cutoff at low frame rates.
        if (previous != null && previous.tip.distanceToSqr(tip) > MAX_STEP_SQ && !continuousArc(previous, tip)) {
            history.edges.clear();
            history.cuts.clear();
            previous = null;
        }
        double arc = previous == null ? 0 : previous.arc + previous.tip.distanceTo(tip);
        Edge current = new Edge(tip, point(-24, 0), point(-25, 0, 1), point(-22, 13), point(-20, 13), now, arc);
        if (previous != null && rise > .01 && now - previous.time <= 1.25 && actor instanceof MountedTrialEntity knight
                && !actor.isInvisible() && (history.cuts.isEmpty() || (long) history.cuts.getFirst().time != (long) now)) {
            cut(knight, previous, current);
        }
        history.edges.addLast(current);
    }

    private boolean continuousArc(Edge previous, Vec3 tip) {
        if (!(actor instanceof MountedTrialEntity knight) || now - previous.time > 1.25) return false;
        // A long cross-arena throw can exceed the teleport cutoff at the middle of its arc.
        // Only connect samples near the expected wheel on the same outbound or return leg.
        if (history.move == Move.RELAY) {
            float priorTick = history.tick - (float) (now - previous.time);
            double radiusSq = RelayPath.RADIUS * RelayPath.RADIUS;
            return previous.tip.distanceToSqr(knight.relayPosition(priorTick)) <= radiusSq
                    && tip.distanceToSqr(knight.relayPosition(history.tick)) <= radiusSq;
        }
        var hit = knight.hitboxes().strike(history.move, (int) history.tick);
        boolean latched = hit != null && hit.sector() || MountedPattern.split(history.move) && history.stroke == 4;
        if (!latched) return false;
        Vec3 center = MountedTechnique.advanceBeforeHit(history.move) ? knight.aim() : knight.center();
        double radius = (hit == null ? knight.hitboxes().get(Key.FINISH_RADIUS) : hit.radius()) + .25 * SCALE;
        return tip.subtract(center).horizontalDistanceSqr() <= radius * radius
                && previous.tip.subtract(center).horizontalDistanceSqr() <= radius * radius;
    }

    // The three existing blade samples span the entire cutting plane. Interpolate the
    // same material point in both poses, even when a different horn becomes lowest.
    private static double rim(double tip, double lip, double tooth, double u, double v) {
        return tip + u * (lip - tip) + v * (tooth - tip);
    }

    private void cut(MountedTrialEntity knight, Edge a, Edge b) {
        Vec3 arena = knight.arena();
        double thickness = SCALE / 16.0;
        for (int i = 0; i < RIM.length; i += 2) {
            // tip=(-25,0), lip-tip=(1,0), tooth-tip=(3,13)
            double v = RIM[i + 1] / 13.0, u = RIM[i] + 25 - 3 * v;
            double ay = rim(a.tip.y, a.lip.y, a.tooth.y, u, v);
            double by = rim(b.tip.y, b.lip.y, b.tooth.y, u, v);
            if (by > ay + 2 * thickness) continue;
            double ax = rim(a.tip.x, a.lip.x, a.tooth.x, u, v);
            double az = rim(a.tip.z, a.lip.z, a.tooth.z, u, v);
            double dx = rim(b.tip.x, b.lip.x, b.tooth.x, u, v) - ax;
            double dz = rim(b.tip.z, b.lip.z, b.tooth.z, u, v) - az;
            double travel = Math.hypot(dx, dz);
            double speed = (travel + Math.max(0, ay - by)) / (b.time - a.time);
            if (speed < .18 * SCALE) continue;
            // Intersect the rim with the tread it is entering. A swing across
            // a ledge must still meet that same tread at the contact point.
            double water = TrialSurface.height(actor.level(), ax + dx, az + dz, arena.y, origin.y) + rise;
            if (!Double.isFinite(water) || ay < water - thickness || by > water + thickness) continue;
            double contact = ay > by ? Mth.clamp((ay - water) / (ay - by), 0, 1) : .5;
            double x = ax + dx * contact, z = az + dz * contact;
            double rx = x - arena.x, rz = z - arena.z;
            if (rx*rx + rz*rz > MountedTrialEntity.ARENA_RADIUS * MountedTrialEntity.ARENA_RADIUS) continue;
            double ground = TrialSurface.height(actor.level(), x, z, arena.y, origin.y);
            if (!Double.isFinite(ground) || Math.abs(ground + rise - water) > .01) continue;
            // A nearly vertical strike has no stable horizontal tangent.
            double tx = travel > .025 ? dx / travel : knight.forward().x;
            double tz = travel > .025 ? dz / travel : knight.forward().z;
            history.cuts.addFirst(new Cut(new Vec3(x, ground, z), tx, tz, now, Math.min(1, speed / (2 * SCALE))));
            return;
        }
    }

    void hoof(PoseStack poses, int side, boolean planted, float run) {
        boolean previous = history.grounded[side];
        history.grounded[side] = planted;
        if (previous || !planted || run < .16F || actor.isInvisible()) return;
        localFrame(poses);
        Vec3 at = point(0, 0);
        double floor = TrialSurface.height(actor.level(), at.x, at.z, origin.y, at.y);
        if (Double.isFinite(floor) && Math.abs(at.y - floor) <= .075 * SCALE) {
            history.foam[side] = new Splash(new Vec3(at.x, floor, at.z), now, run);
        }
    }

    void render(MultiBufferSource buffers) {
        if (history.edges.size() < 2 && history.cuts.isEmpty() && history.foam[0] == null && history.foam[1] == null) return;
        out = buffers.getBuffer(ConsortSourceShader.SWORD_RIBBON);
        if (history.edges.size() >= 2) trail();
        int drops = detail;
        for (Cut cut : history.cuts) {
            int count = Math.min(3, drops);
            spray(cut, count);
            drops -= count;
        }
        for (int i = 0; i < 2; i++) {
            Splash splash = history.foam[i];
            if (splash == null) continue;
            double age = now - splash.time;
            if (age >= 7) history.foam[i] = null;
            else if (age >= 0) foam(splash, i, (float) (age / 7));
        }
    }

    /** Two reusable cross sections. Both axes are one model pixel, even on the smaller thrown blade. */
    private final class Section {
        double x, y, z, ux, uy, uz, nx, ny, nz, age;
        float fade;

        void sample(Edge a, Edge b, double t, double strength) {
            x = Mth.lerp(t, a.tip.x, b.tip.x);
            y = Mth.lerp(t, a.tip.y, b.tip.y);
            z = Mth.lerp(t, a.tip.z, b.tip.z);
            ux = Mth.lerp(t, a.lip.x, b.lip.x) - x;
            uy = Mth.lerp(t, a.lip.y, b.lip.y) - y;
            uz = Mth.lerp(t, a.lip.z, b.lip.z) - z;
            nx = Mth.lerp(t, a.depth.x, b.depth.x) - x;
            ny = Mth.lerp(t, a.depth.y, b.depth.y) - y;
            nz = Mth.lerp(t, a.depth.z, b.depth.z) - z;
            x -= origin.x;
            y -= origin.y;
            z -= origin.z;
            age = now - Mth.lerp(t, a.time, b.time);
            fade = (float) (strength * (1 - age / LIFE));
        }

        void emit(double u, double n, int rgb, int alpha) {
            put(x + ux*u + nx*n, y + uy*u + ny*n, z + uz*u + nz*n, rgb, (int) (alpha * fade));
        }
    }

    private static void band(Section a, Section b, double from, double fromDepth, double to, double toDepth,
                             int outside, int inside, int outerAlpha, int innerAlpha) {
        a.emit(from, fromDepth, outside, outerAlpha);
        b.emit(from, fromDepth, outside, outerAlpha);
        b.emit(to, toDepth, inside, innerAlpha);
        a.emit(to, toDepth, inside, innerAlpha);
    }

    private void trail() {
        int bone = ghost ? 0xc6f7ff : 0xffefd4;
        int wet = ghost ? 0x569dff : 0xaaa9c9;
        int silt = ghost ? 0x394da5 : 0x625877;
        int tar = ghost ? 0x191630 : 0x171220;
        // Index the broken pattern by distance along the stroke. Existing chips stay in place
        // when samples expire, and a long low-FPS sample cannot stretch one chip across the arc.
        boolean close = detail >= 4;
        double pitch = SCALE * (detail >= 12 ? .32 : .52);
        int drops = Math.min(8, detail - 3 * history.cuts.size());
        Section start = new Section(), end = new Section();
        var edges = history.edges.descendingIterator();
        Edge b = edges.next();
        while (edges.hasNext()) {
            Edge a = edges.next();
            double length = b.arc - a.arc;
            double strength = Math.min(1, length / (b.time - a.time) * 1.6 / SCALE);
            if (strength >= .08) {
                start.sample(a, b, 0, strength);
                float fade = start.fade;
                // Group adjacent cells on very long samples. At most eight sections per pair.
                int stride = Math.max(1, Mth.ceil(length / (7 * pitch)));
                double step = pitch * stride;
                int first = Mth.floor(a.arc / step);
                int last = close ? Mth.ceil(b.arc / step) - 1 : first;
                for (int cell = first; cell <= last; cell++) {
                    double t = cell == last ? 1 : ((cell + 1) * step - a.arc) / length;
                    end.sample(a, b, t, strength);
                    int grain = Mth.murmurHash3Mixer(cell * stride + 37);
                    int lip = close ? 1 + (grain & 3) : 2;
                    int back = close ? 7 + (grain >> 3 & 3) : 8;
                    // A chipped bone edge, oily black body and a raised ridge visible edge-on.
                    // All the extra width lies inside the tracked rim, away from the impact edge.
                    band(start, end, 0, 0, lip, 0, bone, wet, 236, 194);
                    band(start, end, lip, 0, back, 0, tar, silt, 205, 110);
                    band(start, end, 1, -1.5, 1, 1.5, wet, bone, 145, 190);
                    if (close) {
                        int fringe = back + 1 + (grain >> 5 & 3);
                        band(start, end, back, 0, fringe, 0, tar, tar, 155, 30);
                        if ((grain & 128) != 0) {
                            band(start, end, back-2, 0, back-1, 0, wet, silt, 160, 98);
                        }
                        if (drops > 0 && (cell & 3) == 1 && cell * step >= a.arc) {
                            shed(start, back, grain, wet, tar);
                            drops--;
                        }
                    }
                    Section swap = start;
                    start = end;
                    end = swap;
                }
                if (close && (first & 3) != 0) {
                    vertex(a.tooth, bone, 140 * fade);
                    vertex(b.tooth, bone, 140 * start.fade);
                    vertex(b.ridge, silt, 64 * start.fade);
                    vertex(a.ridge, silt, 64 * fade);
                }
            }
            b = a;
        }
    }

    /** Sludge leaves the torn inner edge, separates from the blade plane and falls under gravity. */
    private void shed(Section p, int back, int grain, int wet, int tar) {
        double side = (grain < 0 ? -1 : 1) * (1 + p.age * 1.7);
        double u = back + 1 + p.age * .55;
        double w = SCALE * (.05 + .014 * (grain >> 8 & 3)) * (1 - p.age * .09);
        pixel(p.x + p.ux*u + p.nx*side, p.y + p.uy*u + p.ny*side + SCALE*.046*p.age*(1.6 - p.age),
                p.z + p.uz*u + p.nz*side, w, w * (1.1 + p.age*.28), wet, tar, (int)(240 * p.fade));
    }

    private void vertex(Vec3 p, int rgb, float alpha) {
        put(p.x - origin.x, p.y - origin.y, p.z - origin.z, rgb, (int) alpha);
    }

    /** A short gouge, two breaking edges and a few ballistic drops. Reconstruct each
     * splash from its one world-space contact instead of emitting particles per frame. */
    private void spray(Cut cut, int count) {
        double age = (now - cut.time) / SPRAY_LIFE;
        double swell = 4 * age * (1 - age), scale = SCALE * (.45 + .55 * cut.force);
        double x = cut.at.x - origin.x, y = cut.at.y - origin.y + rise + .025, z = cut.at.z - origin.z;
        double length = scale * (.24 + .44 * age);
        double u = cut.dx * length, v = cut.dz * length;
        double width = scale * (.08 + .17 * age);
        double sx = cut.dz * width, sz = -cut.dx * width;
        int alpha = (int) (225 * (1 - age * age));
        put(x-u-sx, y, z-v-sz, 0x19172f, 0);
        put(x-u+sx, y, z-v+sz, 0x19172f, 0);
        put(x+u+sx, y, z+v+sz, 0x090918, alpha);
        put(x+u-sx, y, z+v-sz, 0x090918, alpha);
        for (int side = -1; side <= 1; side += 2) {
            double ox = sx * side, oz = sz * side;
            double lip = y + scale * swell * (side > 0 ? .33 : .22);
            put(x-u+ox, y, z-v+oz, 0x171526, alpha / 2);
            put(x+u+ox, y, z+v+oz, 0x16152f, alpha);
            put(x+u+ox*1.6, lip, z+v+oz*1.6, 0x858bac, alpha);
            put(x+ox*1.6, lip, z+oz*1.6, 0x504b70, alpha);
        }
        for (int i = 0; i < count; i++) {
            int side = (((long) cut.time + i) & 1) == 0 ? 1 : -1;
            double ahead = scale * age * (1.22 - .33 * i);
            double across = scale * side * (.08 + age * (.39 + .13 * i));
            double w = scale * (.065 - .012 * i) * (1 - .38 * age);
            pixel(x + cut.dx*ahead + cut.dz*across, y + w + scale * swell * (.43 + .17*i),
                    z + cut.dz*ahead - cut.dx*across, w, w * (1 + Math.abs(2*age - 1)),
                    i == 2 ? 0xc3d5e8 : 0x676585, 0x211e39, alpha);
        }
    }

    private void foam(Splash splash, int side, float age) {
        int count = Math.min(3, detail);
        for (int i = 0; i < count; i++) {
            double angle = (side == 0 ? Math.PI : 0) + (i - 1) * 1.31 + splash.time % 6;
            double reach = SCALE * (.13 + age * (.25 + splash.speed * .25));
            double x = splash.at.x - origin.x + Math.cos(angle) * reach;
            double z = splash.at.z - origin.z + Math.sin(angle) * reach;
            double y = splash.at.y - origin.y + rise + .035 + age * (1 - age) * SCALE * (.4 + splash.speed * .7 - i * .1);
            double w = SCALE * (i == 0 ? .0625 : .03125) * (1 - age * .42);
            int alpha = (int) (205 * (1 - age * age));
            pixel(x, y, z, w, w, i == 0 ? 0xb6cad8 : 0x849abe, 0x435674, alpha);
        }
    }

    private void pixel(double x, double y, double z, double w, double h, int rim, int shade, int alpha) {
        put(x-w,y+h,z-w,rim,alpha); put(x+w,y+h,z-w,rim,alpha);
        put(x+w,y+h,z+w,rim,alpha); put(x-w,y+h,z+w,rim,alpha);
        put(x-w,y-h,z,shade,alpha); put(x+w,y-h,z,shade,alpha);
        put(x+w,y+h,z,rim,alpha); put(x-w,y+h,z,rim,alpha);
        put(x,y-h,z-w,shade,alpha); put(x,y-h,z+w,shade,alpha);
        put(x,y+h,z+w,rim,alpha); put(x,y+h,z-w,rim,alpha);
    }

    private void put(double x, double y, double z, int rgb, int alpha) {
        PlatformVertexConsumer.addPositionColor(out, pose, (float) x, (float) y, (float) z,
                rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, alpha);
    }
}
