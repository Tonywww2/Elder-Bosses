package com.tonywww.elder_bosses.client.render.mounted;

import static com.tonywww.elder_bosses.arena.MountedScale.SCALE;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.tonywww.elder_bosses.client.indicator.IndicatorArt;
import com.tonywww.elder_bosses.client.indicator.IndicatorProgress;
import com.tonywww.elder_bosses.client.vfx.ClientShaderWorldPass;
import com.tonywww.elder_bosses.client.vfx.ConsortSourceShader;
import com.tonywww.elder_bosses.combat.mounted.FrostWave;
import com.tonywww.elder_bosses.combat.mounted.MountedRanges;
import com.tonywww.elder_bosses.combat.mounted.MountedRanges.Key;
import com.tonywww.elder_bosses.combat.mounted.MountedPattern;
import com.tonywww.elder_bosses.combat.mounted.MountedPattern.Move;
import com.tonywww.elder_bosses.combat.mounted.MountedTechnique;
import com.tonywww.elder_bosses.combat.mounted.MountedTechnique.Strike;
import com.tonywww.elder_bosses.combat.mounted.MountedTrialEntity;
import com.tonywww.elder_bosses.combat.mounted.RelayPath;
import com.tonywww.elder_bosses.combat.mounted.TrialSurface;
import com.tonywww.elder_bosses.platforms.client.PlatformVertexConsumer;
import com.tonywww.elder_bosses.platforms.config.ElderBossesCommonConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Ground geometry in the attack's locked coordinate frame. No particles or extra world pass. */
final class MountedFields {
    private static final double TAU = Math.PI * 2;
    // Keep the outer wave near half a block per sample, even at the enlarged arena rim.
    private static final int SEGMENTS = Math.round(384 * SCALE);
    private static final float[] X = new float[SEGMENTS + 1];
    private static final float[] Z = new float[SEGMENTS + 1];
    private static final int EMBER_TICKS = 8;
    private static final double WAVE_OFFSET = 0.02;
    private record Palette(int trail, int root, int base, int side, int lip, int glint) {}
    private static final Palette PULSE = new Palette(0x68432391, 0xcb3444db, 0xec3286ff,
            0xea5fd6ff, 0xffedfdff, 0xe8a4f6ff);
    private static final Palette ICE = new Palette(0x6623399d, 0xd22263f2, 0xf13fa5ff,
            0xea63edff, 0xfff1ffff, 0xe8bcffff);
    private static final Palette VIOLET = new Palette(0x74332b98, 0xcd5346ee, 0xf05a8aff,
            0xe782baff, 0xfff3f8ff, 0xe4d6c5ff);

    static {
        for (int i = 0; i <= SEGMENTS; i++) {
            X[i] = (float) Math.sin(i * TAU / SEGMENTS);
            Z[i] = (float) Math.cos(i * TAU / SEGMENTS);
        }
    }

    private final PoseStack.Pose pose;
    private final VertexConsumer out;
    private final IndicatorArt art = new IndicatorArt();
    private final int markAlpha;
    private final double opacity;
    private final int segments;
    private final int flameSamples;
    private final int detail;
    private final Vec3 eye;
    private final Level level;
    private final Vec3 origin;
    private final double arenaY;
    final double surfaceRise;
    final MountedRanges ranges;
    private final double waveWidth;
    private final double lipHeight;
    // Slabs and stair quadrants have constant support within a half-block cell.
    // Direct-mapped, render-local storage also remembers missing surfaces.
    private final long[] cells = new long[256];
    private final double[] heights = new double[cells.length];
    private TreadClip treadClip;

    private MountedFields(PoseStack.Pose pose, VertexConsumer out, double opacity, int segments,
                          MountedTrialEntity actor, Vec3 eye, int detail, double surfaceRise) {
        this.pose = pose;
        this.out = out;
        this.opacity = opacity;
        this.markAlpha = (int) Math.min(255, Math.round(255 * opacity * 1.6));
        this.segments = Math.min(segments, Math.round(48 * SCALE));
        this.flameSamples = Math.min(Math.min(segments, 96), 4 * detail);
        this.surfaceRise = surfaceRise;
        this.ranges = actor.hitboxes();
        this.waveWidth = ranges.waveWidth(actor.moveKind());
        // The configured height is measured from the terrain, even with a raised layer of mud.
        this.lipHeight = ranges.waveHeight(actor.moveKind()) - surfaceRise - WAVE_OFFSET;
        this.detail = detail;
        this.eye = eye;
        this.level = actor.level();
        this.origin = actor.center();
        this.arenaY = actor.arena().y;
    }

    double ground(double x, double z) {
        double wx = origin.x + x, wz = origin.z + z;
        int sx = Mth.floor(wx * 2), sz = Mth.floor(wz * 2);
        long cell = BlockPos.asLong(sx, 1, sz); // nonzero, even at the world origin
        int slot = (31 * sx + sz) & (cells.length - 1);
        if (cells[slot] != cell) {
            cells[slot] = cell;
            heights[slot] = TrialSurface.height(level, wx, wz, arenaY, origin.y) - origin.y;
        }
        return heights[slot];
    }

    static void render(MountedTrialEntity actor, float partial, PoseStack stack, MultiBufferSource buffers) {
        Move move = actor.moveKind();
        boolean finale = move == Move.DEFEATED;
        boolean split = MountedPattern.split(move);
        boolean special = FrostWave.special(move);
        boolean technique = MountedTechnique.handles(move);
        if (!finale && (!actor.isAlive() || (!technique && !split && !special
                && move != Move.PULSE && move != Move.RELAY))) return;
        if (ClientShaderWorldPass.renderingShadow()) return;
        float tick = actor.moveTick(partial);
        float t = MountedPattern.phase(move, tick);
        if (split ? t >= 106 : t >= MountedPattern.duration(move)) return;
        if (move == Move.RELAY && t > RelayPath.CATCH) return;
        if (special && t >= FrostWave.finish(move) + EMBER_TICKS) return;
        Strike strike = technique ? actor.hitboxes().strike(move, (int) t) : null;
        Strike recent = technique ? actor.hitboxes().strike(move, Math.max(0, (int) t - 8)) : null;
        boolean impact = recent != null && !recent.path() && t >= recent.start() && t < recent.start() + 8;
        Strike first = technique ? actor.hitboxes().strike(move, 0) : null;
        boolean furrow = first != null && first.path() && t >= first.start() && t < first.end() + 7;
        if (technique && strike == null && !impact && !furrow) return;

        Vec3 center = actor.center();
        var cfg = ElderBossesCommonConfig.VALUES.indicators();
        Vec3 view = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        double distanceSq = view.distanceToSqr(center);
        if (move == Move.RELAY || MountedTechnique.travels(move)) {
            // Range applies to the throwing lane. At the far wall the player may be more
            // than a full render distance away from the caster while standing in the lane.
            Vec3 start = move == Move.RELAY && t < RelayPath.ARRIVE ? actor.relayOrigin() : center;
            Vec3 span = actor.aim().subtract(start);
            double along = Mth.clamp(view.subtract(start).dot(span) / Math.max(1e-8, span.lengthSqr()), 0, 1);
            distanceSq = view.distanceToSqr(start.add(span.scale(along)));
        }
        boolean marks = cfg.enabled() && distanceSq <= cfg.renderDistance() * cfg.renderDistance();
        boolean spit = move == Move.SPIT && strike != null && t >= strike.start() - 5;
        boolean wave = move == Move.PULSE || special;
        boolean surfacing = split && ((t >= 4 && t < 12) || t >= 28);
        boolean vortex = move == Move.UNDERTOW && t >= FrostWave.VORTEX_RELEASE - 16 && t < FrostWave.launch(move) + 8;
        int detail = 0;
        if (finale || impact || surfacing || wave || spit || furrow) {
            var vfx = ElderBossesCommonConfig.VALUES.skillVfx();
            if (vfx.enabled() && distanceSq <= vfx.renderDistance() * vfx.renderDistance()) {
                detail = vfx.particleBudgetPerBossPerTick();
            }
        }
        boolean effects = detail > 0 && (finale || impact || surfacing || furrow || vortex
                || (move == Move.PULSE && t < 124));
        // Projectile and wave bodies are visible even with all optional overlays disabled.
        boolean hazard = spit || (move == Move.PULSE && t >= MountedPattern.waveStart(0))
                || (special && t >= FrostWave.launch(move) && t <= FrostWave.finish(move));
        boolean warning = marks && !finale && (!special || t < FrostWave.launch(move)) && (!technique || strike != null)
                && (move != Move.PULSE || t >= MountedPattern.waveStart(0) - 16);
        boolean embers = special && t > FrostWave.finish(move) && detail > 0;
        if (!effects && !hazard && !warning && !embers) return;
        stack.pushPose();
        try {
            double offset = wave ? WAVE_OFFSET : Math.max(0.01, cfg.surfaceOffset());
            double surfaceRise = MountedMire.surfaceRise(actor, partial);
            stack.translate(center.x - Mth.lerp(partial, actor.xOld, actor.getX()),
                    center.y - Mth.lerp(partial, actor.yOld, actor.getY()) + offset + surfaceRise,
                    center.z - Mth.lerp(partial, actor.zOld, actor.getZ()));
            // Shared translucent POSITION_COLOR quads, with vanilla shading, depth test and no depth writes.
            MountedFields field = new MountedFields(stack.last(), buffers.getBuffer(ConsortSourceShader.SWORD_RIBBON),
                    marks ? cfg.opacity() : 0, cfg.maxSegmentsPerShape(), actor, view.subtract(center), detail, surfaceRise);
            TrialGroundEffects fx = effects || spit ? new TrialGroundEffects(field, offset, detail) : null;
            if (technique) {
                field.technique(actor, move, t, partial, strike, impact && effects ? recent : null, fx);
                if (furrow && effects) fx.furrow(move, actor.aim().subtract(center), actor.forward(), t, first);
            } else if (move == Move.PULSE) {
                if (effects) {
                    fx.lift(t);
                    field.charge(t);
                }
                field.pulse(t, actor.arena().subtract(center));
            } else if (special) {
                Vec3 arena = actor.arena().subtract(center);
                if (vortex && effects) fx.vortex(t, actor.forward(), arena, detail);
                if (warning || hazard) field.frost(move, t, actor.forward(), arena);
                if (t >= FrostWave.launch(move)) field.fire(move, 0, t, actor.forward(), arena);
            } else if (split) {
                if (marks) field.split(move, t, actor.forward());
                if (effects) {
                    fx.erupt(Vec3.ZERO, t - 28, 1.3);
                    if (t < 12) fx.dive(actor.visualPosition(partial).subtract(center), t);
                    else fx.separation(move, tick, t, actor.forward());
                }
            } else if (finale) {
                fx.defeat(t);
            } else if (move == Move.RELAY) {
                field.relay(t, actor);
            }
            field.art.draw(stack.last(), buffers, field::ground);
        } finally {
            stack.popPose();
        }
    }

    private void technique(MountedTrialEntity actor, Move move, float t, float partial, Strike strike,
                           Strike impact, TrialGroundEffects fx) {
        Vec3 forward = actor.forward();
        Strike section = strike != null ? strike : impact;
        if (section == null) return;
        int windup = 0;
        // Chained swings each begin their own cue when the previous contact ends.
        for (int i = 0; i < section.segment(); i++) windup = ranges.strike(move, windup).end();
        var cue = IndicatorProgress.sample(t, windup, section.start());
        // The previous sweep's spray can outlive its warning, even as CRUSH switches to a line.
        Vec3 at = MountedTechnique.advanceBeforeHit(move) ? actor.aim().subtract(origin) : Vec3.ZERO;
        if (impact != null && impact.sector() && !impact.hoof()) {
            Vec3 contact = move == Move.WHIRL && impact.segment() == 0 ? actor.initialFacing() : forward;
            fx.impact(at.add(contact.scale(impact.radius() * 0.7)), t - impact.start(), 0.47);
        }
        if (section.hoof()) {
            Vec3 hoof = MountedTechnique.hoofCenter(actor.aim().subtract(origin), forward);
            if (strike != null && opacity > 0) arc(hoof, section.radius(), 0, TAU, cue);
            if (impact != null) fx.erupt(hoof, t - impact.start(), 1.15);
        } else if (section.path()) {
            if (opacity > 0) movingLane(move, actor.aim(), section, t, cue);
        } else if (section.line()) {
            Vec3 a = MountedTechnique.lineStart(move, origin, forward).subtract(origin);
            Vec3 b = MountedTechnique.lineEnd(move, origin, forward, actor, section).subtract(origin);
            if (a.distanceToSqr(b) < 1e-8) return;
            if (strike != null && opacity > 0) lane(a, b, section.radius(), false, cue);
            if (move == Move.SPIT && fx != null && strike != null) {
                TrialTechniquePose pose = new TrialTechniquePose(TrialPoseInput.capture(actor, partial), t);
                fx.spit(forward, b, pose, t, t - section.start(), section.end() - section.start());
            }
            if (impact != null && impact.line()) {
                float age = t - impact.start();
                if (move == Move.SPIT) {
                    fx.impact(b, age, 0.62);
                } else {
                    fx.slam(a, b, age, move == Move.CRUSH ? 1.35 : 1);
                }
            }
        } else if (strike != null && opacity > 0) {
            arc(at, section.radius(), Math.atan2(forward.x, forward.z), 2 * section.halfAngle(), cue);
        }
    }

    private void movingLane(Move move, Vec3 aim, Strike attack, float t, IndicatorProgress cue) {
        if (t < attack.start()) {
            Vec3[] path = new Vec3[attack.end() - attack.start() + 1];
            int far = 0;
            for (int i = 0; i < path.length; i++) {
                path[i] = MountedTechnique.cuttingEdge(move, origin, aim, attack.start() - 1 + i).subtract(origin);
                if (path[i].horizontalDistanceSqr() > path[far].horizontalDistanceSqr()) far = i;
            }
            // The thrown blade briefly retraces a straight stretch before the hoof strike.
            if (move == Move.RUSH_THROW) lane(path[0], path[far], attack.radius(), false, cue);
            else lane(path, attack.radius(), false, cue);
            return;
        }

        float sample = Math.min(t, attack.end() - 1);
        Vec3 at = MountedTechnique.cuttingEdge(move, origin, aim, sample).subtract(origin);
        Vec3 previous = MountedTechnique.cuttingEdge(move, origin, aim, sample - 1).subtract(origin);
        lane(previous, at, attack.radius(), false, IndicatorProgress.ACTIVE);
        if ((int) sample + 1 < attack.end()) {
            Vec3[] ahead = new Vec3[attack.end() - (int) sample];
            ahead[0] = at;
            for (int i = 1; i < ahead.length; i++) {
                ahead[i] = MountedTechnique.cuttingEdge(move, origin, aim, (int) sample + i).subtract(origin);
            }
            lane(ahead, attack.radius(), false, null);
        }
    }

    private void split(Move move, float t, Vec3 forward) {
        if (t < 32) {
            arc(Vec3.ZERO, ranges.get(Key.SPLIT_IMPACT_RADIUS), 0, TAU, IndicatorProgress.sample(t, 0, 28));
        }
        if (t >= 32 && t < 44) roll(move, t, forward, 40);
        if (move == Move.SPLIT && t >= 60 && t < 72) roll(move, t, forward, 68);
        if ((t >= 38 && t < 63) || (t >= 67 && t < 92)) {
            int lane = t < 64 ? 0 : 1;
            float sample = Math.min(t, lane == 0 ? 62 : 91);
            Vec3 horse = MountedPattern.horse(Vec3.ZERO, forward, sample);
            Vec3 end = MountedPattern.laneEnd(Vec3.ZERO, forward, lane);
            double r = ranges.get(Key.CHARGE_RADIUS);
            if (MountedPattern.charging(t)) {
                lane(horse, end, r, true, null);
                Vec3 previous = MountedPattern.horse(Vec3.ZERO, forward, sample - 1);
                lane(previous, horse, r, true, IndicatorProgress.ACTIVE);
            } else {
                lane(horse, end, r, true, IndicatorProgress.sample(t, lane == 0 ? 38 : 67, lane == 0 ? 50 : 78));
            }
        }
        if (t >= 92) {
            arc(Vec3.ZERO, ranges.get(Key.FINISH_RADIUS), Math.atan2(forward.x, forward.z),
                    2 * ranges.angle(Key.FINISH_HALF_ANGLE), IndicatorProgress.sample(t, 92, 101));
        }
    }

    private void roll(Move move, float t, Vec3 forward, int start) {
        float sample = Mth.clamp(t, start - 1, start + 3);
        Vec3 rider = MountedPattern.rider(Vec3.ZERO, Vec3.ZERO, forward, move, sample);
        Vec3 end = MountedPattern.rider(Vec3.ZERO, Vec3.ZERO, forward, move, start + 3);
        double radius = ranges.get(Key.ROLL_RADIUS);
        if (t >= start) {
            lane(rider, end, radius, false, null);
            Vec3 previous = MountedPattern.rider(Vec3.ZERO, Vec3.ZERO, forward, move, sample - 1);
            lane(previous, rider, radius, false, IndicatorProgress.ACTIVE);
        } else {
            lane(rider, end, radius, false, IndicatorProgress.sample(t, start - 8, start));
        }
    }

    /** Only the XZ projection is needed here. The warning follows the ground under the flight. */
    private void relay(float t, MountedTrialEntity actor) {
        boolean returning = t >= RelayPath.ARRIVE;
        double radius = ranges.relayRadius(returning);
        int launch = returning ? RelayPath.RETURN : RelayPath.LAUNCH;
        int end = returning ? RelayPath.CATCH : RelayPath.ARRIVE;
        // At ARRIVE the outgoing hit and the return warning coexist.
        if (RelayPath.active(Mth.ceil(t))) {
            Vec3 previous = actor.relayPosition(t - 1).subtract(origin);
            lane(previous, actor.relayPosition(t).subtract(origin),
                    ranges.relayRadius(t > RelayPath.RETURN), false, IndicatorProgress.ACTIVE);
        }
        if (t < launch) {
            Vec3[] path = new Vec3[end - launch + 1];
            for (int i = 0; i < path.length; i++) path[i] = actor.relayPosition(launch + i).subtract(origin);
            lane(path, radius, false, IndicatorProgress.sample(t, returning ? RelayPath.ARRIVE : 0, launch));
            return;
        }
        if (t < end) {
            Vec3[] ahead = new Vec3[end - (int) t + 1];
            ahead[0] = actor.relayPosition(t).subtract(origin);
            for (int i = 1; i < ahead.length; i++) {
                ahead[i] = actor.relayPosition((int) t + i).subtract(origin);
            }
            lane(ahead, radius, false, null);
        }
    }

    private int fillColor(IndicatorProgress cue) {
        boolean red = cue.red() || cue.active();
        int rgb = red ? IndicatorProgress.RED_RGB : IndicatorProgress.WARM_RGB;
        int alpha = (int) Math.round(255 * opacity * (red ? .87 : .7));
        return alpha << 24 | rgb;
    }

    /** Carry one texture phase through the moving colour boundary, even on long straight edges. */
    private double chain(double x, double z, double u, double v, double phase, double fill, int stage) {
        if (fill <= 0) return art.chain(x, z, u, v, phase, 0, markAlpha);
        if (fill >= 1) return art.chain(x, z, u, v, phase, stage, markAlpha);
        double a = Mth.lerp(fill, x, u), b = Mth.lerp(fill, z, v);
        phase = art.chain(x, z, a, b, phase, stage, markAlpha);
        return art.chain(a, b, u, v, phase, 0, markAlpha);
    }

    /** The white circumference stays at full reach. The gold chain tracks the growing fill. */
    private void arc(Vec3 c, double r, double yaw, double span, IndicatorProgress cue) {
        int count = Math.max(3, (int) Math.round(segments * span / TAU));
        int edge = IndicatorArt.stage(cue, 1), inside = fillColor(cue);
        int stage = IndicatorArt.stage(cue, 0);
        double start = yaw - span / 2;
        double x = Math.sin(start), z = Math.cos(start);
        double full = r * cue.fill();
        double rim = 0, front = 0;
        boolean sector = span < TAU - 1e-6;
        if (sector) chain(c.x, c.z, c.x + x*r, c.z + z*r, 0, cue.fill(), stage);
        for (int i = 1; i <= count; i++) {
            double next = start + span * i / count;
            double nx = Math.sin(next), nz = Math.cos(next);
            radialStrip(c.x, c.z, x, z, nx, nz, 0, 0, full, full, r, inside);
            rim = art.chain(c.x + x*r, c.z + z*r, c.x + nx*r, c.z + nz*r, rim, edge, markAlpha);
            if (full > .22 && full < r - .21) {
                front = art.chain(c.x + x*full, c.z + z*full, c.x + nx*full, c.z + nz*full, front, stage, markAlpha);
            }
            x = nx;
            z = nz;
        }
        if (sector) chain(c.x, c.z, c.x + x*r, c.z + z*r, 0, cue.fill(), stage);
        int accents = sector || r < 2 ? 1 : 4;
        double width = Math.min(1.55 * SCALE, Math.min(1.15*r, .7*r*span));
        if (width < .85) return;
        for (int i = 0; i < accents; i++) {
            double dx = Math.sin(yaw + i * TAU / accents), dz = Math.cos(yaw + i * TAU / accents);
            art.crest(c.x + dx*r, c.z + dz*r, dx, dz, width, sector, edge, markAlpha);
            if (r >= 3) art.arrow(c.x + dx*r*.6, c.z + dz*r*.6, dx, dz, width*.6,
                    IndicatorArt.stage(cue, .6), markAlpha);
        }
    }

    private void lane(Vec3 a, Vec3 b, double radius, boolean horse, IndicatorProgress cue) {
        lane(new Vec3[]{a,b}, radius, horse, cue);
    }

    /** A null cue marks only the route ahead of an already moving contact disk. */
    private void lane(Vec3[] path, double radius, boolean horse, IndicatorProgress cue) {
        int last = path.length - 1;
        double length = 0;
        for (int i = 1; i <= last; i++) length += path[i].subtract(path[i-1]).horizontalDistance();
        if (length < 0.02) {
            if (cue != null) arc(path[0], radius, 0, TAU, cue);
            return;
        }
        int inside = cue == null ? 0 : fillColor(cue);
        int stage = cue == null ? 0 : IndicatorArt.stage(cue, 0);
        double total = length + 2 * radius;
        double front = cue == null ? -radius : total * cue.fill() - radius;
        double[] phases = new double[2]; // Both chains start at the rear diamond and run to the nose.
        int first = 1;
        while (first < last && path[first].subtract(path[0]).horizontalDistanceSqr() < 1e-12) first++;
        Vec3 normal = right(path[0], path[first]);
        if (cue != null) cap(path[0], normal, radius, front, true, phases, stage, inside);
        double width = Math.min((horse ? 1.1 : .9) * SCALE, 1.25 * radius);
        // Keep the remaining arrows anchored to the destination as the path shortens.
        double spacing = (horse ? 2.7 : 3.2) * SCALE;
        double arrow = length < spacing ? length * .5 : (length - spacing * .5) % spacing;
        double distance = 0;
        for (int i = first; i <= last; i++) {
            Vec3 a = path[i-1], b = path[i];
            double step = b.subtract(a).horizontalDistance();
            if (step < 1e-6) continue;
            Vec3 next = right(a, path[Math.min(last, i + 1)]);
            if (next.lengthSqr() < 1e-12) next = right(a, b);
            span(a.x, a.z, normal.x * radius, normal.z * radius, b.x, b.z, next.x * radius,
                    next.z * radius, (front - distance) / step, phases, stage, inside);
            while (arrow <= distance + step) {
                if (length > width && arrow > (cue == null ? radius : 0) + width*.5) {
                    double f = (arrow - distance) / step;
                    int color = cue == null ? 0 : IndicatorArt.stage(cue, (arrow + radius) / total);
                    art.arrow(Mth.lerp(f, a.x, b.x), Mth.lerp(f, a.z, b.z),
                            (b.x - a.x) / step, (b.z - a.z) / step, width, color, markAlpha);
                }
                arrow += spacing;
            }
            distance += step;
            normal = next;
        }
        if (cue != null) cap(path[last], normal, radius, front - length, false, phases, stage, inside);
    }

    private static Vec3 right(Vec3 from, Vec3 to) {
        return new Vec3(to.z - from.z, 0, from.x - to.x).normalize();
    }

    private void cap(Vec3 at, Vec3 n, double r, double front, boolean rear, double[] phases, int stage, int inside) {
        int steps = Math.max(2, segments / 4);
        double tip = rear ? -r : r;
        double width = Math.min(1.8 * SCALE, 1.25 * r);
        if (width >= .85) {
            art.crest(at.x - n.z*tip, at.z + n.x*tip, -n.z, n.x, width, !rear,
                    front > tip || stage == 2 ? stage : 0, markAlpha);
        }
        double d = rear ? -r : 0, w = rear ? 0 : r;
        for (int i = 1; i <= steps; i++) {
            double angle = (i / (double) steps - (rear ? 1 : 0)) * Math.PI * .5;
            double next = r * Math.sin(angle), breadth = r * Math.cos(angle);
            double x = at.x - n.z*d, z = at.z + n.x*d;
            double u = at.x - n.z*next, v = at.z + n.x*next;
            span(x, z, n.x*w, n.z*w, u, v, n.x*breadth, n.z*breadth,
                    (front - d)/(next - d), phases, stage, inside);
            d = next;
            w = breadth;
        }
    }

    /** Fill through both round ends and the intervening straight or curved ribbon by distance. */
    private void span(double x, double z, double rx, double rz, double u, double v, double ru, double rv,
                      double fraction, double[] phases, int stage, int color) {
        if (stage == 2) fraction = 1;
        phases[0] = chain(x-rx, z-rz, u-ru, v-rv, phases[0], fraction, stage);
        phases[1] = chain(x+rx, z+rz, u+ru, v+rv, phases[1], fraction, stage);
        if (fraction < 0) return;
        double fill = Math.min(1, fraction);
        int rows = (int) Math.ceil(fill * Math.hypot(u-x, v-z) / .75);
        int across = Math.max(1, (int) Math.ceil(2 * Math.max(Math.hypot(rx,rz), Math.hypot(ru,rv)) / .75));
        double ax = x, az = z, bx = rx, bz = rz;
        for (int row = 1; row <= rows; row++) {
            double f = fill * row / rows;
            double cx = Mth.lerp(f, x, u), cz = Mth.lerp(f, z, v);
            double dx = Mth.lerp(f, rx, ru), dz = Mth.lerp(f, rz, rv);
            for (int i = 0; i < across; i++) {
                double left = 2.0*i/across - 1, right = 2.0*(i+1)/across - 1;
                flat(ax+bx*left, az+bz*left, cx+dx*left, cz+dz*left,
                        cx+dx*right, cz+dz*right, ax+bx*right, az+bz*right, color);
            }
            ax = cx; az = cz; bx = dx; bz = dz;
        }
        if (fraction < 1) art.chain(ax-bx, az-bz, ax+bx, az+bz, 0, stage, markAlpha);
    }

    private void frost(Move move, float t, Vec3 forward, Vec3 arena) {
        boolean inward = move == Move.UNDERTOW;
        boolean warning = t < FrostWave.launch(move);
        IndicatorProgress cue = warning ? IndicatorProgress.sample(t, 0, FrostWave.launch(move)) : IndicatorProgress.ACTIVE;
        int farTick = inward ? FrostWave.launch(move) : FrostWave.finish(move);
        double r = FrostWave.radius(move, warning ? farTick : t);
        if (r < 0) return;
        double outer = r + waveWidth * 0.5;
        double angle = ranges.angle(inward ? Key.UNDERTOW_GAP_HALF_ANGLE : Key.FAN_HALF_ANGLE);
        double gap = ranges.get(Key.FAN_CHANNEL_HALF_WIDTH);
        if (!inward && outer * Math.sin(angle) <= gap) return;
        double start = inward ? angle : Math.asin(gap / outer);
        double stop = inward ? Math.PI : angle;
        double yaw = Math.atan2(forward.x, forward.z);
        double[] phases = warning ? new double[2] : null;
        for (int side = -1; side <= 1; side += 2) {
            // Join the two halves of the returning wave behind the caster. The fan has two separate wings.
            boolean reverse = warning && inward && side == 1;
            if (warning && !inward) phases[0] = phases[1] = 0;
            frostArc(move, t, arena, yaw, side, reverse ? stop : start, reverse ? start : stop,
                    r, warning ? cue : null, phases);
            if (opacity <= 0) continue;
            if (warning || inward) {
                double along = inward ? 0 : gap / Math.sin(angle);
                double dx = Math.sin(yaw + side * angle), dz = Math.cos(yaw + side * angle);
                boundary(arena, 0, 0, dx, dz, warning ? along : Math.max(0, r - 3 * SCALE),
                        warning ? outer : r - 0.55 * SCALE, cue, inward, false);
            }
            if (!inward) {
                // The fan grows from the parallel edges of its safe channel.
                double from = gap / Math.tan(angle);
                double limit = FrostWave.radius(move, farTick) + waveWidth * .5;
                double to = Math.sqrt(limit*limit - gap*gap);
                if (!warning) {
                    from = Math.max(from, Math.sqrt(outer*outer - gap*gap) + 0.1);
                    to = Math.min(from + 2.25 * SCALE, to);
                }
                boundary(arena, side * gap * forward.z, -side * gap * forward.x, forward.x, forward.z,
                        from, to, cue, false, true);
            }
            waveArrows(move, forward, arena, yaw, side, start, stop,
                    warning ? outer : r + (inward ? -.95 : .95) * SCALE, cue);
        }
    }

    /** The outer wall clips the far end of each ray. In a fan, the safe lane clips the near end. */
    private void frostArc(Move move, float t, Vec3 arena, double yaw, int side, double start,
                          double stop, double r, IndicatorProgress cue, double[] phases) {
        boolean inward = move == Move.UNDERTOW;
        boolean fan = move == Move.FAN;
        double half = waveWidth * 0.5;
        double inner = cue == null ? Math.max(0, r - half) : 0, outer = r + half;
        double margin = MountedTrialEntity.ARENA_RADIUS * MountedTrialEntity.ARENA_RADIUS
                - arena.x * arena.x - arena.z * arena.z;
        int count = Math.max(4, (int) Math.ceil(Math.abs(stop - start) * (cue == null ? outer * 2 : segments / TAU)));
        double x = Math.sin(yaw + side * start), z = Math.cos(yaw + side * start);
        double lo = fan ? outer : inner, hi = Math.min(outer, edge(arena, margin, x, z));
        for (int i = 1; i <= count; i++) {
            double angle = start + (stop - start) * i / count;
            double nx = Math.sin(yaw + side * angle), nz = Math.cos(yaw + side * angle);
            double nlo = fan ? Math.max(inner, ranges.get(Key.FAN_CHANNEL_HALF_WIDTH) / Math.sin(angle)) : inner;
            double nhi = Math.min(outer, edge(arena, margin, nx, nz));
            if (lo <= hi || nlo <= nhi) {
                double ax = x, az = z, aLo = lo, aHi = hi;
                double bx = nx, bz = nz, bLo = nlo, bHi = nhi;
                if (lo > hi || nlo > nhi) {
                    // One end is outside. Intersect the near chord with the arena instead of
                    // discarding the whole strip (up to half a block next to the safe channel).
                    double cut = wallCut(arena, margin, x*lo, z*lo, nx*nlo, nz*nlo, lo <= hi);
                    double cx = Mth.lerp(cut, x*lo, nx*nlo), cz = Mth.lerp(cut, z*lo, nz*nlo);
                    if (lo > hi) {
                        ax = cx;
                        az = cz;
                        aLo = aHi = 1;
                    } else {
                        bx = cx;
                        bz = cz;
                        bLo = bHi = 1;
                    }
                }
                // Keep ripples anchored to direction as the number of strips changes.
                float seed = (float) (angle * SEGMENTS / TAU);
                if (cue != null) {
                    // Each ray begins at its clipped channel or wall, so the safe gap stays clear even at full red.
                    double a = inward ? aHi : aLo, b = inward ? bHi : bLo;
                    double fa = Mth.lerp(cue.fill(), a, inward ? aLo : aHi);
                    double fb = Mth.lerp(cue.fill(), b, inward ? bLo : bHi);
                    radialStrip(0, 0, ax, az, bx, bz, a, b, fa, fb, outer, fillColor(cue));
                    int rim = IndicatorArt.stage(cue, inward ? 0 : 1);
                    phases[0] = art.chain(ax*aHi, az*aHi, bx*bHi, bz*bHi, phases[0], rim, markAlpha);
                    if (cue.fill() > 0 && cue.fill() < 1 && Math.max(aHi - fa, bHi - fb) > .21) {
                        phases[1] = art.chain(ax*fa, az*fa, bx*fb, bz*fb, phases[1],
                                IndicatorArt.stage(cue, 0), markAlpha);
                    }
                } else if (inward) {
                    crest(ICE, t, seed, ax, az, bx, bz, aHi, bHi, aLo, bLo);
                } else {
                    crest(VIOLET, t, seed, ax, az, bx, bz, aLo, bLo, aHi, bHi);
                }
            }
            x = nx;
            z = nz;
            lo = nlo;
            hi = nhi;
        }
    }

    /** Short strips hug the ground. Large wave forecasts use coarser bands far from the player. */
    private void radialStrip(double cx, double cz, double dx, double dz, double nx, double nz,
                             double a, double b, double endA, double endB, double radius, int color) {
        double span = Math.max(Math.abs(endA - a), Math.abs(endB - b));
        if (span < 1e-6) return;
        double step = 0;
        while (step < span) {
            double x = cx + dx*a, z = cz + dz*a, u = cx + nx*b, v = cz + nz*b;
            double ex = (x+u)*.5 - eye.x, ez = (z+v)*.5 - eye.z;
            double stride = radius < 20 || ex*ex + ez*ez < 12*12 ? .5 : 2.5;
            double f = Math.min(1, stride / (span - step));
            a = Mth.lerp(f, a, endA);
            b = Mth.lerp(f, b, endB);
            flat(x,z, cx+dx*a,cz+dz*a, cx+nx*b,cz+nz*b, u,v, color);
            step += stride;
        }
    }

    private static double wallCut(Vec3 arena, double margin, double x, double z, double u, double v, boolean exiting) {
        double dx = u - x, dz = v - z;
        double a = dx*dx + dz*dz;
        if (a < 1e-12) return exiting ? 0 : 1;
        double b = (arena.x - x)*dx + (arena.z - z)*dz;
        double c = margin + 2*(arena.x*x + arena.z*z) - x*x - z*z;
        double root = Math.sqrt(Math.max(0, b*b + a*c));
        return Mth.clamp((exiting ? b + root : b - root) / a, 0, 1);
    }

    private void boundary(Vec3 arena, double x, double z, double dx, double dz,
                          double from, double to, IndicatorProgress cue, boolean inward, boolean channel) {
        double ax = arena.x - x, az = arena.z - z;
        double radius = MountedTrialEntity.ARENA_RADIUS - 0.06 * SCALE;
        double mid = ax * dx + az * dz;
        double half = Math.sqrt(Math.max(0, radius*radius - ax*ax - az*az + mid*mid));
        to = Math.min(to, mid + half);
        from = Math.max(from, mid - half);
        if (to <= from) return;
        double a = inward ? to : from, b = inward ? from : to;
        double progress = channel && cue.fill() > 0 ? 1 : cue.fill();
        chain(x + dx*a, z + dz*a, x + dx*b, z + dz*b, 0, progress, IndicatorArt.stage(cue, 0));
    }

    /** Use the same clipped radial intervals as the fill. Keep the whole arrow clear of safe lanes. */
    private void waveArrows(Move move, Vec3 forward, Vec3 arena, double yaw, int side, double start,
                            double stop, double outer, IndicatorProgress cue) {
        if (outer < 2 * SCALE) return;
        int sign = move == Move.UNDERTOW ? -1 : 1;
        double margin = MountedTrialEntity.ARENA_RADIUS * MountedTrialEntity.ARENA_RADIUS
                - arena.x * arena.x - arena.z * arena.z;
        int count = Math.max(1, (int) Math.ceil((stop - start) / .48));
        for (int i = 0; i < count; i++) {
            double angle = start + (stop - start) * (i + .5) / count;
            double dx = Math.sin(yaw + side * angle), dz = Math.cos(yaw + side * angle);
            double lo = move == Move.FAN ? ranges.get(Key.FAN_CHANNEL_HALF_WIDTH) / Math.sin(angle) : 0;
            double hi = Math.min(outer, edge(arena, margin, dx, dz));
            if (hi - lo < 2) continue;
            int rows = cue.active() ? 1 : Mth.clamp((int) ((hi - lo) / (5 * SCALE)), 1, 3);
            for (int row = 0; row < rows; row++) {
                double progress = (row + .5) / rows;
                double r = cue.active() ? outer : sign < 0 ? Mth.lerp(progress, hi, lo) : Mth.lerp(progress, lo, hi);
                double width = Math.min(.95 * SCALE, r * (stop - start) / count * .7);
                if (width < .75) continue;
                double x = dx*r, z = dz*r;
                double u = dz * width*.5, v = -dx * width*.5;
                double a = dx * width*.28, b = dz * width*.28;
                if (fits(move, forward, arena, x+a+u, z+b+v) && fits(move, forward, arena, x+a-u, z+b-v)
                        && fits(move, forward, arena, x-a+u, z-b+v) && fits(move, forward, arena, x-a-u, z-b-v)) {
                    art.arrow(x, z, dx*sign, dz*sign, width, IndicatorArt.stage(cue, progress), markAlpha);
                }
            }
        }
    }

    private boolean fits(Move move, Vec3 forward, Vec3 arena, double x, double z) {
        double dx = x - arena.x, dz = z - arena.z;
        double limit = MountedTrialEntity.ARENA_RADIUS - 0.06 * SCALE;
        return dx*dx + dz*dz <= limit*limit && (move == Move.PULSE || FrostWave.covers(move, forward, x, z, ranges));
    }

    /** Two staggered streams climb the mud column, flaring once per actual pulse. */
    private void charge(float t) {
        float lift = TrialConstructModel.ease(t, 4, 44) - TrialConstructModel.ease(t, 92, 124);
        if (lift <= 0) return;
        float flash = 0;
        for (int wave = 0; wave < 3; wave++) {
            int start = MountedPattern.waveStart(wave);
            flash += TrialConstructModel.ease(t, start - 6, start) - TrialConstructModel.ease(t, start, start + 9);
        }
        int count = Math.min(14, detail);
        for (int i = 0; i < count; i++) {
            float p = (t / 29 + (i >> 1) * 0.618f) % 1;
            float angle = t * 0.087f + p * 4.5f + (i & 1) * Mth.PI;
            double radial = SCALE * (1.16 - 0.34 * p + 0.35 * flash);
            double dx = Mth.sin(angle), dz = Mth.cos(angle);
            double x = dx * radial, z = dz * radial, y = ground(x, z);
            if (!Double.isFinite(y)) continue;
            double width = SCALE * (0.12 + 0.07 * flash) * lift * 4 * p * (1 - p);
            double low = y + SCALE * lift * p * 3.65;
            double h = width * (4 + 2 * flash);
            double u = dz * width, v = -dx * width;
            flameStep(x, z, u, v, low, low + h, 0x893254ef, 0x006decff);
            flameStep(x, z, u*0.5, v*0.5, low + h*0.20, low + h*0.55, PULSE.side, PULSE.lip);
            flameStep(x + u*0.25, z + v*0.25, u*0.25, v*0.25, low + h*0.55, low + h*0.75,
                    PULSE.glint, 0x7044aaff);
        }
    }

    private void pulse(float t, Vec3 arena) {
        // Draw the next countdown under any waves that have already launched.
        if (opacity > 0) {
            for (int i = 0; i < 3; i++) {
                int start = MountedPattern.waveStart(i);
                if (t < start - 16 || t >= start) continue;
                var cue = IndicatorProgress.sample(t, start - 16, start);
                double radius = MountedTrialEntity.ARENA_RADIUS;
                frostArc(Move.PULSE, t, arena, 0, 1, 0, TAU, radius, cue, new double[2]);
                waveArrows(Move.PULSE, Vec3.ZERO, arena, 0, 1, 0, TAU, radius + waveWidth*.5, cue);
            }
        }
        for (int i = 0; i < 3; i++) {
            float remaining = MountedPattern.waveStart(i) - t;
            double r = MountedPattern.waveRadius(i, t);
            if (r >= 0) wave(arena, r, t);
            if (remaining <= 0) fire(Move.PULSE, i, t, Vec3.ZERO, arena);
        }
    }

    /** Clip each radial edge at the far intersection with the arena circle, even for off-centre casts. */
    private void wave(Vec3 arena, double r, float t) {
        double inner = Math.max(0, r - waveWidth * 0.5);
        double outer = r + waveWidth * 0.5;
        double margin = MountedTrialEntity.ARENA_RADIUS * MountedTrialEntity.ARENA_RADIUS
                - arena.x * arena.x - arena.z * arena.z;
        double last = Math.min(outer, edge(arena, margin, X[0], Z[0]));
        // Sample every tread near the camera. Coarsen the far side of a large ring.
        int stride = Mth.clamp((int) (SEGMENTS * 0.55 / (TAU * outer)), 1, 16);
        for (int prev = 0; prev < SEGMENTS;) {
            double dx = X[prev] * r - eye.x, dz = Z[prev] * r - eye.z;
            double distanceSq = dx * dx + dz * dz;
            int step = distanceSq < 16 * 16 ? stride : Math.min(16, 2 * stride);
            int i = Math.min(SEGMENTS, prev + step);
            double next = Math.min(outer, edge(arena, margin, X[i], Z[i]));
            if (last > inner || next > inner) {
                double a = Math.min(inner, last), b = Math.min(inner, next);
                crest(PULSE, t, i, X[prev], Z[prev], X[i], Z[i], a, b, last, next);
            }
            last = next;
            prev = i;
        }
    }

    /** Independent angular samples keep the flame steps steady across terrain and ring LOD changes.
     * The white edge always follows the live wave. Spent blue sparks stay where the edge passed. */
    private void fire(Move move, int index, float t, Vec3 forward, Vec3 arena) {
        if (detail == 0) return;
        boolean pulse = move == Move.PULSE;
        double r = pulse ? MountedPattern.waveRadius(index, t) : FrostWave.radius(move, t);
        Palette colors = pulse ? PULSE : move == Move.UNDERTOW ? ICE : VIOLET;
        int count = flameSamples;
        int now = Mth.floor(t);
        for (int i = 0; i < count; i++) {
            int k = i * SEGMENTS / count;
            double x = X[k], z = Z[k];
            if (r > 0.3) tongue(move, forward, arena, colors, x, z, r, t, k, -1);
            // Each alternate spoke can retain one short-lived, world-anchored afterimage.
            if ((i & 1) == 0) continue;
            int born = now - (now + (i >> 1) * 5 + index) % EMBER_TICKS;
            float age = t - born;
            double previous = pulse ? MountedPattern.waveRadius(index, born) : FrostWave.radius(move, born);
            if (age >= 1 && previous > 0.3) {
                tongue(move, forward, arena, colors, x, z, previous, t, k, age);
            }
        }
    }

    private void tongue(Move move, Vec3 forward, Vec3 arena, Palette colors, double dx, double dz,
                        double radius, float t, int seed, float age) {
        boolean dying = age >= 0;
        double x = dx * radius, z = dz * radius;
        double d = (x - eye.x)*(x - eye.x) + (z - eye.z)*(z - eye.z);
        double rangeSq = dying ? 26*26 : 52*52;
        if (d >= rangeSq) return;
        double visibility = Math.min(1, 4 * (1 - d / rangeSq));
        double flicker = Mth.sin(0.54F*t + seed) + Mth.sin(0.33F*t - 0.43F*seed);
        double half = visibility * Math.min(radius * 0.045, (4.5 + Math.round(flicker)) * SCALE / 16);
        double u = dz * half, v = -dx * half;
        // Clip both ends, including the outside corners closest to the fan's safe channel.
        if (!fits(move, forward, arena, x - u, z - v) || !fits(move, forward, arena, x + u, z + v)) return;
        double y = ground(x, z);
        if (!Double.isFinite(y)) return;
        if (dying) {
            // The blue ash drifts upward in place, with no second white damage line.
            double fade = (EMBER_TICKS - age) / (EMBER_TICKS - 1.0);
            int alpha = (int) (145 * fade);
            flameStep(x, z, u*fade, v*fade, y, y + 0.48 * fade, alpha << 24 | 0x4135c9, 0x407cff);
            double lift = y + 0.28 + age * 0.115;
            flameStep(x, z, u*0.16, v*0.16, lift, lift + 0.16, alpha << 24 | 0x69ccff, 0x408cff);
            return;
        }
        // The hot white core stops at the actual jump threshold. The taller, translucent
        // blue forks and free sparks above it are intentionally discontinuous.
        double lip = y + lipHeight;
        double h = visibility * (8 + Math.round(flicker * 3)) / 16.0;
        double lean = flicker > 0 ? 0.5 : -0.5;
        flameStep(x, z, u, v, y + Math.min(0.0625, lipHeight * 0.5), lip, colors.root, colors.lip);
        flameStep(x, z, u, v, lip, lip + h * 0.5, colors.side, 0x773474f8);
        flameStep(x + u*lean, z + v*lean, u*0.5, v*0.5, lip + h * 0.5, lip + h, 0x773474f8, 0x004944fa);
        if (half > 0.18 && d < 32*32) {
            double spark = lip + h * 0.68;
            flameStep(x - u*lean, z - v*lean, u*0.18, v*0.18, spark, spark + 0.125, 0xa84f96ff, 0x697ce5ff);
            flameStep(x, z, u*0.25, v*0.25, lip, lip + h * 0.34, colors.glint, 0x5055bfff);
        }
    }

    private void flameStep(double x, double z, double u, double v, double y, double top, int base, int tip) {
        vertex(x - u, y, z - v, base);
        vertex(x + u, y, z + v, base);
        vertex(x + u, top, z + v, tip);
        vertex(x - u, top, z - v, tip);
    }

    private static double edge(Vec3 arena, double margin, double x, double z) {
        double projection = arena.x * x + arena.z * z;
        return Math.max(0, projection + Math.sqrt(Math.max(0, margin + projection * projection)));
    }

    private void flat(double x1, double z1, double x2, double z2,
                      double x3, double z3, double x4, double z4, int color) {
        band(x1,z1, x2,z2, x3,z3, x4,z4, 0, 0, color, color);
    }

    /** All wave strips use absolute directions relative to the emitter. Swapping the lead
     *  and trail radii reverses both the translucent wake and the stepped crest. */
    private void crest(Palette colors, float t, float seed, double x, double z, double nx, double nz,
                       double a, double b, double leadA, double leadB) {
        double ca = leadA - (leadA - a) * 0.37, cb = leadB - (leadB - b) * 0.37;
        double flutter = Mth.sin(0.53f*t + 2.1f*seed) + Mth.sin(0.26f*t - 0.65f*seed);
        double h = lipHeight - Math.min(lipHeight * 0.35, (2 - Math.round(flutter)) / 32.0);
        double backHeight = h - Math.min(h * 0.5, 0.125);
        band(x*a, z*a, nx*b, nz*b, nx*cb, nz*cb, x*ca, z*ca, 0, 0, colors.trail, colors.root);
        band(x*leadA, z*leadA, nx*leadB, nz*leadB, nx*cb, nz*cb, x*ca, z*ca, 0, h, colors.base, colors.side);
        // Give the crest real horizontal width so the contact stays legible from above.
        double backA = ca + (a - ca) * 0.24, backB = cb + (b - cb) * 0.24;
        band(x*ca, z*ca, nx*cb, nz*cb, nx*backB, nz*backB, x*backA, z*backA, h, backHeight, colors.lip, colors.glint);
        if (detail > 0) {
            // A broken cobalt fringe fills in between the larger, angularly stable tongues.
            double height = (6 + Math.round(flutter * 2)) / 16.0;
            band(x*backA, z*backA, nx*backB, nz*backB, nx*backB, nz*backB, x*backA, z*backA,
                    backHeight, h + height, 0x895283ff, 0x002827dc);
        }
    }

    /** Keep a single quad on flat terrain. Near the viewer split only where a tread actually changes. */
    void band(double x1, double z1, double x2, double z2, double x3, double z3, double x4, double z4,
              double low, double high, int base, int top) {
        double x = (x1+x2+x3+x4)*0.25, z = (z1+z2+z3+z4)*0.25;
        double y = ground(x, z);
        if ((x-eye.x)*(x-eye.x) + (z-eye.z)*(z-eye.z) < 12*12) {
            int sx = Mth.floor((origin.x + Math.min(Math.min(x1,x2), Math.min(x3,x4))) * 2);
            int ex = Mth.floor((origin.x + Math.max(Math.max(x1,x2), Math.max(x3,x4))) * 2);
            int sz = Mth.floor((origin.z + Math.min(Math.min(z1,z2), Math.min(z3,z4))) * 2);
            int ez = Mth.floor((origin.z + Math.max(Math.max(z1,z2), Math.max(z3,z4))) * 2);
            for (int i = sx; i <= ex; i++) {
                for (int j = sz; j <= ez; j++) {
                    double height = ground(i*0.5 + 0.25 - origin.x, j*0.5 + 0.25 - origin.z);
                    if (Double.compare(height, y) == 0) continue;
                    if (treadClip == null) treadClip = new TreadClip();
                    treadClip.draw(sx, ex, sz, ez, x1,z1, x2,z2, x3,z3, x4,z4, low, high, base, top);
                    return;
                }
            }
        }
        if (!Double.isFinite(y)) return;
        vertex(x1, y + low, z1, base);
        vertex(x2, y + low, z2, base);
        vertex(x3, y + high, z3, top);
        vertex(x4, y + high, z4, top);
    }

    /** Carry each strip's gradient through all four cuts. A convex strip ends with at most
     * eight vertices, but a turning lane can fold. Each cut keeps at most floor(1.5*n)
     * vertices, so the worst case for four cuts is 4 -> 6 -> 9 -> 13 -> 19. */
    private final class TreadClip {
        private final double[] a = new double[19*3];
        private final double[] b = new double[13*3];

        void draw(int sx, int ex, int sz, int ez, double x1, double z1, double x2, double z2,
                  double x3, double z3, double x4, double z4, double low, double high, int base, int top) {
            for (int i = sx; i <= ex; i++) {
                for (int j = sz; j <= ez; j++) {
                    double x = i*0.5 - origin.x, z = j*0.5 - origin.z;
                    double y = ground(x + 0.25, z + 0.25);
                    if (!Double.isFinite(y)) continue;
                    a[0] = x1; a[1] = z1; a[2] = 0;
                    a[3] = x2; a[4] = z2; a[5] = 0;
                    a[6] = x3; a[7] = z3; a[8] = 1;
                    a[9] = x4; a[10] = z4; a[11] = 1;
                    int n = clip(a, b, 12, 0, x, 1);
                    n = clip(b, a, n, 0, x + 0.5, -1);
                    n = clip(a, b, n, 1, z, 1);
                    n = clip(b, a, n, 1, z + 0.5, -1);
                    // Fan in pairs of triangles. Repeat the last vertex for an odd triangle.
                    for (int k = 3; k + 3 < n; k += 6) {
                        for (int v = 0; v < 4; v++) {
                            int p = v == 0 ? 0 : Math.min(k + (v-1)*3, n-3);
                            double f = a[p+2];
                            vertex(a[p], y + Mth.lerp(f, low, high), a[p+1], blend(base, top, f));
                        }
                    }
                }
            }
        }

        private static int clip(double[] src, double[] dst, int n, int axis, double edge, int sign) {
            int out = 0;
            for (int i = 0, prev = n-3; i < n; prev = i, i += 3) {
                double d = sign*(src[i+axis] - edge), last = sign*(src[prev+axis] - edge);
                if (d*last < 0) {
                    double f = last / (last - d);
                    for (int j = 0; j < 3; j++) dst[out++] = Mth.lerp(f, src[prev+j], src[i+j]);
                }
                if (d >= 0) {
                    for (int j = 0; j < 3; j++) dst[out++] = src[i+j];
                }
            }
            return out;
        }

        private static int blend(int base, int top, double f) {
            if (f == 0 || base == top) return base;
            if (f == 1) return top;
            int argb = 0;
            for (int shift = 0; shift <= 24; shift += 8) {
                argb |= (int) Math.round(Mth.lerp(f, base >>> shift & 255, top >>> shift & 255)) << shift;
            }
            return argb;
        }
    }

    void vertex(double x, double y, double z, int color) {
        PlatformVertexConsumer.addPositionColor(out, pose, (float) x, (float) y, (float) z,
                color >> 16 & 255, color >> 8 & 255, color & 255, color >>> 24);
    }
}
