package com.tonywww.elder_bosses.client.render.mounted;

import static com.tonywww.elder_bosses.arena.MountedScale.SCALE;
import static com.tonywww.elder_bosses.client.render.mounted.TrialMesh.Part.*;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.tonywww.elder_bosses.client.render.mounted.TrialMesh.Part;
import com.tonywww.elder_bosses.client.render.mounted.TrialMesh.Tone;
import com.tonywww.elder_bosses.combat.mounted.FrostWave;
import com.tonywww.elder_bosses.combat.mounted.MountedPattern;
import com.tonywww.elder_bosses.combat.mounted.MountedPattern.Move;
import com.tonywww.elder_bosses.combat.mounted.MountedTechnique;
import com.tonywww.elder_bosses.combat.mounted.RelayPath;
import com.tonywww.elder_bosses.combat.mounted.TrialSurface;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Putrescent Knight, steed and cleaver. Local coordinates are pixels, +Y up and +Z forward. */
final class TrialConstructModel {
    static final Part[] FUSES = {FUSE0, FUSE1, FUSE2, FUSE3};
    private final PoseStack poses;
    private final TrialMesh.Sink sink;
    private boolean powerDown, charged;
    private float vent, clock, flinch, airflow;
    private final CleaverPose.Arm[] limbs = new CleaverPose.Arm[2];
    private Move move;
    private float time, guard, relayTwist, relayLean, relayLead, relayHeight;
    private Level level;
    private Vec3 root;
    private MountedMire mire;
    private MountedMotion motion;
    private float liftPixels;
    private float sinYaw, cosYaw;

    TrialConstructModel(PoseStack poses, MultiBufferSource buffers, int light, int overlay,
                        Entity entity, Vec3 world, float partial, float yaw, MountedMire mire, MountedMotion motion) {
        this(poses, TrialMesh.batch(buffers, light, overlay, motion));
        this.motion = motion;
        align(poses, entity, world, partial, yaw);
        // Only the local rig is enlarged. The server already supplies world-space motion.
        poses.scale(SCALE, SCALE, SCALE);
        this.mire = mire;
        level = entity.level();
        root = world;
        sinYaw = Mth.sin(yaw * Mth.DEG_TO_RAD);
        cosYaw = Mth.cos(yaw * Mth.DEG_TO_RAD);
    }

    TrialConstructModel(PoseStack poses, TrialMesh.Sink sink) {
        this.poses = poses;
        this.sink = sink;
    }

    private void draw(Part part) {
        draw(part, -1, Tone.ICE);
    }

    private void draw(Part part, int index) {
        draw(part, index, Tone.ICE);
    }

    private void draw(Part part, int index, Tone tone) {
        sink.emit(part, index, powerDown ? Tone.OFF : tone, poses);
    }

    private void pivot(float x, float y, float z) {
        poses.pushPose();
        poses.translate(x / 16, y / 16, z / 16);
    }

    static void align(PoseStack poses, Entity entity, Vec3 world, float partialTick, float yaw) {
        poses.translate(world.x - Mth.lerp(partialTick, entity.xOld, entity.getX()),
                world.y - Mth.lerp(partialTick, entity.yOld, entity.getY()),
                world.z - Mth.lerp(partialTick, entity.zOld, entity.getZ()));
        poses.mulPose(Axis.YP.rotationDegrees(-yaw));
    }

    static float ease(float t, int start, int end) {
        float f = Mth.clamp((t - start) / (end - start), 0, 1);
        return f * f * (3 - 2 * f);
    }

    void drawRider(TrialPoseInput actor, float tick, float age, boolean showGauge, MountedAnimation.Transition transition) {
        move = actor.moveKind();
        time = tick;
        int duration = MountedPattern.duration(move);
        guard = switch (move) {
            case IDLE, APPROACH, ORBIT, TURN, RETREAT, GALLOP, WHEEL -> 1;
            case INTRO -> ease(tick, 3, 21);
            case LEASH, DEFEATED -> 1 - ease(tick, 0, 15);
            case DORMANT, LANDING -> 0;
            case STAGGER -> ease(tick, actor.staggerDuration() - 10, actor.staggerDuration());
            default -> 1 - ease(tick, 0, 8) + ease(tick, duration - 9, duration);
        };
        charged = actor.ghostPhase();
        clock = age;
        // Overlay a quick recoil and a smaller counter-swing. Never displace an active contact.
        float elapsed = 10 - actor.hurtTicks();
        flinch = ease(elapsed, 0, 2) - 1.24F * ease(elapsed, 2, 6) + .24F * ease(elapsed, 6, 10);
        float sampleTime = switch (move) {
            case IDLE, DORMANT -> age % 67;
            case APPROACH -> tick % 27;
            default -> tick;
        };
        MountedAnimation.Pose source = MountedAnimation.sample(move.name(), sampleTime, transition);
        if (source != null) {
            sourcePose(source, actor, tick, showGauge);
            return;
        }
        if (move == Move.DEFEATED) {
            defeated(tick);
            return;
        }
        if (move == Move.PULSE) {
            pulse(actor, tick, showGauge);
            return;
        }
        if (MountedTechnique.handles(move) || move == Move.GALLOP || move == Move.WHEEL
                || move == Move.DORMANT || move == Move.LEASH || move == Move.INTRO) {
            technique(actor, tick, showGauge);
            return;
        }
        if (move == Move.STAGGER || move == Move.LANDING) {
            interrupted(move, tick, actor.staggerDuration(), showGauge);
            return;
        }
        if (move == Move.UNDERTOW || move == Move.FAN) {
            tide(actor, tick, showGauge);
            return;
        }
        boolean split = MountedPattern.split(move);
        float phase = MountedPattern.phase(move, tick);
        boolean free = move == Move.IDLE || move == Move.APPROACH;
        float run = free ? actor.stride() : 0;
        float breath = free ? (1 - run) * Mth.sin(age * Mth.TWO_PI / 60) : 0;
        float dive = split ? ease(phase, 5, 12) - ease(phase, 106, 114) : 0;
        float load = split ? ease(phase, 0, 6) - ease(phase, 6, 12) : 0;
        float gait = age * Mth.TWO_PI / 10;
        airflow = dive;
        if (!split || !MountedPattern.detached(phase)) {
            if (split && phase >= 95) remount(phase);
            else quadruped(gait, run, dive, .62F * load, 19 * load);
        }

        // The jump height and translational charge are supplied once by visualPosition().
        float detached = split ? ease(phase, 12, 28) - ease(phase, 103, 112) : 0;
        float turn = split ? ease(phase, 36, 48) : 0;
        if (move == Move.SPLIT) turn -= ease(phase, 64, 76);
        float roll = Mth.sin(turn * Mth.PI);
        float slam = split ? ease(phase, 7, 19) - ease(phase, 21, 28) : 0;
        float land = split ? ease(phase, 24, 28) - ease(phase, 30, 36) : 0;
        float stop = split ? ease(phase, 46, 49) - ease(phase, 50, 57) : 0;
        if (move == Move.SPLIT) stop -= ease(phase, 74, 77) - ease(phase, 78, 85);
        float bounce = split ? saddleLoad(phase) : 0;
        float height = Mth.lerp(detached, 36, 18.5F) - 3 * dive * (1 - detached)
                + 15 * roll - 4.34F * load - 2.5F * land - 2 * Math.abs(stop) + bob(gait, run);
        if (split && phase > 106) {
            // Clear the withers after the final cut, then ride the same suspension as the steed.
            float vault = ease(phase, 106, 109) - ease(phase, 109, 112);
            height = Mth.lerp(ease(phase, 106, 111), height, 36 - 7 * saddleBuckle(phase)) + 4.5F * vault;
        }
        int hit = 101, end = 106;
        float reach = 0, swing = 0, pitch = 360 * turn + 9 * run + 16 * load - 19 * slam
                + 16 * land + 13 * stop + 10 * bounce;
        float wind = 0, cast = 0, signal = 0, brace = 0, recoil = 0;
        if (split) {
            reach = ease(phase, hit - 7, hit) - ease(phase, end, end + 6);
            swing = 70 * (ease(phase, hit - 9, hit) - 2 * ease(phase, hit, end)
                    + ease(phase, end, end + 9));
        } else if (move == Move.RELAY) {
            wind = ease(tick, 0, 15) - ease(tick, 15, RelayPath.LAUNCH);
            cast = ease(tick, 15, RelayPath.LAUNCH) - ease(tick, RelayPath.LAUNCH + 1, 37);
            signal = ease(tick, 38, 49) - ease(tick, RelayPath.RETURN - 3, 60);
            brace = ease(tick, 60, 71) - ease(tick, RelayPath.CATCH, 80);
            recoil = ease(tick, RelayPath.CATCH, 80) - ease(tick, 80, MountedPattern.duration(move));
            swing = 42 * wind - 29.4F * cast + 29.4F * brace - 31 * recoil;
            pitch += -14 * wind + 15 * cast - 9 * signal + 12 * brace - 18 * recoil;
        }
        if (free) {
            height += .42F * breath - .8F * flinch;
            pitch += 1.6F * breath - 10 * flinch;
            swing += 5 * flinch;
        }
        pivot(0, height, 0);
        poses.mulPose(Axis.YP.rotationDegrees(swing + 9 * reach));
        poses.mulPose(Axis.XP.rotationDegrees(pitch));
        cabin(-0.55F * swing, 15 * slam - 12 * land - 11 * stop, showGauge ? Math.max(0, actor.strain()) : -1,
                actor.staggerProtected());
        if (move == Move.RELAY) {
            relayTwist = swing;
            relayLean = pitch;
            relayLead = actor.relayLeadPixels();
            relayHeight = actor.relayHeightPixels();
            poseArm(1, 7 + 62 * wind + 18 * signal - 7 * cast, 112 * wind + 58 * cast + 122 * signal + 34 * brace,
                    13 + 7.5F * cast);
            poseArm(-1, 7 + 21 * cast + 32 * signal + 45 * recoil - 7 * brace,
                    36 * wind + 142 * signal + 55.5F * brace + 98 * recoil, 13 + 7.5F * brace);
        } else if (free) {
            float pendulum = 17 * run * Mth.sin(gait) + 2.5F * breath;
            poseArm(-1, 7 + 9 * flinch, 6 + pendulum + 17 * flinch, 13);
            poseArm(1, 7 + 6 * flinch, 6 - pendulum + 12 * flinch, 13);
        } else {
            arm(-1, slam, roll, reach, height);
            arm(1, slam, roll, 0, height);
        }
        poses.popPose();
    }

    private void sourcePose(MountedAnimation.Pose source, TrialPoseInput actor, float tick, boolean showGauge) {
        float phase = MountedPattern.phase(move, tick);
        boolean split = MountedPattern.split(move);
        boolean death = move == Move.DEFEATED;
        powerDown = move == Move.DORMANT || death && tick >= 10;
        float run = actor.stride();
        float lift = source.value(MountedAnimation.Joint.FRAME);
        if (!(split && MountedPattern.detached(phase)) && !(death && tick >= 46)) {
            float dive = death ? ease(tick, 28, 46) : split && phase < 12 ? ease(phase, 5, 12) : 0;
            float vent = move == Move.SPIT ? new TrialTechniquePose(actor, tick).nozzle : 0;
            // Match the proxy's 30-tick tail cycle at handoff, then ease back to the entity clock.
            float horseClock = clock;
            if (split && phase >= 114 && phase < 127) {
                float shift = Mth.positiveModulo(phase - clock + 15, 30) - 15;
                horseClock += shift * (1 - ease(phase, 114, 127));
            }
            SourceSteed.draw(poses, sink, source, mire, motion, horseClock, run, dive, 13*lift, vent,
                    powerDown, charged, this::ground);
        }
        if (move == Move.PULSE) {
            float surge = 0;
            for (int i = 0; i < 3; i++) {
                int start = MountedPattern.waveStart(i);
                surge += ease(tick, start - 5, start) - ease(tick, start, start + 8);
            }
            drawColumn(tick, lift, surge);
        }
        if (!death || tick < 64) {
            poses.pushPose();
            if (death) poses.translate(0, -3.5F * ease(tick, 40, 64), 0);
            float recoil = move == Move.IDLE || move == Move.APPROACH ? flinch : 0;
            new SourceRider(poses, sink, source, powerDown, charged).draw(actor, tick, clock, recoil, showGauge);
            poses.popPose();
        }
        if (death) deathRing(tick);
    }

    private void tide(TrialPoseInput actor, float tick, boolean showGauge) {
        Move move = actor.moveKind();
        boolean pull = move == Move.UNDERTOW;
        int start = pull ? FrostWave.VORTEX_RELEASE : FrostWave.launch(move);
        int end = FrostWave.finish(move);
        float release = ease(tick, start - 6, start);
        float wind = ease(tick, 0, start - 10) * (1 - release);
        float hold = release * (1 - ease(tick, end, MountedPattern.duration(move)));
        float travel = Mth.clamp((tick - start) / (end - start), 0, 1);
        float kick = ease(tick, start - 3, start) - ease(tick, start, start + 8);
        float stop = ease(tick, end - 6, end) - ease(tick, end, end + 12);

        float spread, pitch, length, lean, brace;
        if (pull) {
            // Open to a wide T, then draw the conductors towards the chest as the ring closes.
            spread = 7 + 100 * wind + (85 - 100 * travel) * hold;
            pitch = 3 * wind + (3 + 63 * travel) * hold;
            length = 13 + 9 * wind + (15 - 13 * travel) * hold;
            lean = 9 * wind + (13 - 24 * travel) * hold - 6 * kick - 7 * stop;
            brace = 0.08F * wind + 0.14F * hold + 0.25F * stop;
        } else {
            // Tuck beside the visor, punch down either side of the safe lane and sweep apart.
            spread = 7 - 10 * wind + (36 + 36 * travel) * hold;
            pitch = 112 * wind + (49 - 18 * travel) * hold;
            length = 13 + 4 * wind + (10.5F - 2 * travel) * hold;
            lean = -15 * wind + (16 - 12 * travel) * hold + 6 * kick;
            brace = 0.12F * wind + 0.18F * hold + 0.25F * kick;
        }
        quadruped(0, 0, 0, brace, 24 * brace - 8 * wind);
        pivot(0, 36 - 7 * brace, 0);
        poses.mulPose(Axis.XP.rotationDegrees(lean));
        cabin(0, -0.65F * lean + 7 * stop, showGauge ? Math.max(0, actor.strain()) : -1, actor.staggerProtected());
        // Reverse the travelling glints on the arm bones for the inward current.
        int step = tick < end ? Math.floorMod(Mth.floor((tick - start) / 4) + (pull ? 0 : 2), 3) : 1;
        int lamp = pull ? 3 - step : 1 + step;
        poseArm(-1, spread, pitch, length, lamp);
        poseArm(1, spread, pitch, length, lamp);
        poses.popPose();
    }

    private void cabin(float turn, float nod, float gauge, boolean protectedState) {
        float sway = Mth.sin(clock * Mth.TWO_PI / 60);
        for (int side = -1; side <= 1; side += 2) {
            pivot(side * 6, -1, -2);
            poses.mulPose(Axis.XP.rotationDegrees(23 + 38 * airflow + 8 * sway + 9 * flinch));
            poses.mulPose(Axis.ZP.rotationDegrees(side * 11 - .2F * turn));
            draw(STREAMER, side < 0 ? 0 : 1);
            poses.popPose();
        }
        // The sternum rides off-centre above the pelvis. The heavy side trails the upper grip.
        draw(WAIST);
        pivot(8 * guard, 6 + 4 * guard, 10 * guard);
        poses.mulPose(Axis.ZP.rotationDegrees(-23 * guard));
        poses.mulPose(Axis.XP.rotationDegrees(12 * guard));
        draw(BODY);
        draw(COLLAR);
        if (charged) draw(CORE);
        if (gauge >= 0) {
            if (protectedState) draw(BREAKER);
            else for (int i = 0; i < FUSES.length; i++) {
                draw(FUSES[i], -1, i < gauge * FUSES.length ? Tone.AMBER : Tone.OFF);
            }
        }
        pivot(0, 11, 0);
        poses.mulPose(Axis.ZP.rotationDegrees(23 * guard));
        poses.mulPose(Axis.YP.rotationDegrees(31 - 13 * guard + .65F * turn + 4 * sway));
        float bend = 16 + 41 * guard + nod * .24F - 9 * flinch - 12 * airflow;
        poses.mulPose(Axis.XP.rotationDegrees(bend));
        draw(SPINE);
        pivot(0, 7.3F, 6);
        float tip = -17 + .28F * nod - 9 * flinch + 6 * Mth.sin((clock - 4) * Mth.TWO_PI / 60);
        poses.mulPose(Axis.XP.rotationDegrees(tip));
        draw(NAPE);
        pivot(0, -2.8F, 8.5F);
        poses.mulPose(Axis.XP.rotationDegrees(-tip - bend - 9 * guard + nod * .4F));
        poses.mulPose(Axis.YP.rotationDegrees(turn * .35F - 31 + 4 * guard));
        draw(HEAD);
        draw(VISOR, -1, charged ? Tone.ICE : Tone.AMBER);
        poses.popPose();
        poses.popPose();
        poses.popPose();
        poses.popPose();
    }

    private void interrupted(Move move, float tick, int duration, boolean showGauge) {
        boolean landing = move == Move.LANDING;
        int end = Math.max(1, duration);
        int warning = Math.min(10, end);
        float charge = landing ? 0 : Mth.clamp((tick - (end - warning)) / warning, 0, 1);
        float rise = charge * charge * (3 - 2 * charge);
        float restart = 4 * rise * (1 - rise);
        // During the descent the world path already supplies height. Fold the linkages only.
        float tuck = landing ? 1 - ease(tick, 3, MountedPattern.duration(Move.LANDING)) : 0;
        float down = landing ? 0 : 1 - rise;
        float release = down * (ease(tick, 0, 2) - ease(tick, 2, 6));
        float compression = down * (ease(tick, 3, 6) - ease(tick, 6, 11));
        float buckle = down * ease(tick, 1, 7) + 0.15F * compression + 0.6F * tuck;
        float slump = down * ease(tick, 3, 9);
        powerDown = !landing && tick >= 3 && charge == 0;

        // Lower the axle first. Keep the forehooves planted as the ribs collapse.
        quadruped(0, 0, 0, buckle, 36 * buckle - 18 * restart);
        float pitch = 34 * slump - 16 * release + 8 * compression - 13 * restart + 12 * tuck;
        pivot(0, 36 - 7 * buckle - 2 * slump, 0);
        poses.mulPose(Axis.XP.rotationDegrees(pitch));
        poses.mulPose(Axis.ZP.rotationDegrees(-7 * slump + 5 * release));
        float gauge = landing || tick < 3 ? 1 : charge;
        cabin(0, 17 * slump - 25 * restart, showGauge ? gauge : -1, false);
        float spread = 7 + 44 * release + 20 * tuck + 15 * restart;
        float extension = 13 + 5.5F * slump;
        poseArm(-1, spread, pitch + 15 * slump + 48 * tuck, extension);
        poseArm(1, spread, pitch + 6 * slump + 48 * tuck, extension);
        poses.popPose();
    }

    private void arm(int side, float slam, float roll, float reach, float height) {
        // Keep the end of the sweep at chest level from both the saddle and the ground.
        float pitch = 0, length = 13;
        if (reach > 0) {
            // Skeleton lengths stay in authored model pixels when damage radii change.
            double radius = 4.5 * 16;
            double forward = reach * Math.sqrt(radius * radius - 11 * 11);
            double drop = Mth.lerp(reach, 19.5F, height + 4 - 20);
            pitch = (float) Math.toDegrees(Math.atan2(forward, drop));
            length = (float) Math.hypot(forward, drop) - 6.5F;
        }
        poseArm(side, 7 - 7 * reach, 152 * slam + pitch + 56 * roll, length);
    }

    private void poseArm(int side, float spread, float pitch, float length) {
        poseArm(side, spread, pitch, length, 2);
    }

    private void poseArm(int side, float spread, float pitch, float length, int lamp) {
        int index = side < 0 ? 0 : 1;
        limbs[index] = new CleaverPose.Arm(side, spread, pitch, length, lamp);
        if (limbs[1 - index] != null) {
            CleaverPose.render(poses, sink, limbs, move, time, guard, powerDown, charged, relayTwist, relayLean, relayLead, relayHeight);
        }
    }

    private void technique(TrialPoseInput actor, float tick, boolean showGauge) {
        TrialTechniquePose p = new TrialTechniquePose(actor, tick);
        powerDown = p.dormant;
        vent = p.nozzle;
        quadruped(p.gait, p.run, 0, p.crouch, p.neck, p.rear, p.lateral);
        float angle = p.rear * 38 * Mth.DEG_TO_RAD;
        float rise = 11 * Mth.sin(angle) + 12 * (Mth.cos(angle) - 1);
        float shift = 11 * (Mth.cos(angle) - 1) - 12 * Mth.sin(angle);
        pivot(0, 36 - 7 * p.crouch + rise + bob(p.gait, p.run), shift);
        poses.mulPose(Axis.YP.rotationDegrees(p.twist));
        poses.mulPose(Axis.XP.rotationDegrees(p.lean));
        poses.mulPose(Axis.ZP.rotationDegrees(p.bank));
        cabin(p.look, p.nod, showGauge ? actor.strain() : -1, actor.staggerProtected());
        poseArm(-1, p.left.spread, p.left.pitch, p.left.length);
        poseArm(1, p.right.spread, p.right.pitch, p.right.length);
        poses.popPose();
    }

    private void pulse(TrialPoseInput actor, float tick, boolean showGauge) {
        float lift = ease(tick, 4, 44) - ease(tick, 92, 124);
        float brace = ease(tick, 0, 6) - ease(tick, 6, 17);
        float rebound = ease(tick, 117, 124) - ease(tick, 124, 139);
        float surge = 0;
        for (int i = 0; i < 3; i++) {
            int start = MountedPattern.waveStart(i);
            surge += ease(tick, start - 5, start) - ease(tick, start, start + 8);
        }
        float crouch = .49F * brace + .37F * rebound;
        liftPixels = 13 * lift;
        pivot(0, liftPixels, 0);
        quadruped(0, 0, 0, crouch, 19 * crouch + 12 * lift, .6F * lift, 0);
        poses.popPose();
        drawColumn(tick, lift, surge);
        pivot(0, 36 + 48 * lift - 7 * crouch, 0);
        poses.mulPose(Axis.XP.rotationDegrees(16 * brace + 14 * rebound - 8 * lift + 19 * surge));
        cabin(0, 21 * lift - 12 * surge, showGauge ? actor.strain() : -1, actor.staggerProtected());
        float spread = 7 + 109 * lift - 49 * surge;
        float pitch = 34 * brace + 13 * lift + 18 * surge;
        poseArm(-1, spread, pitch, 13 + 6 * lift + 5 * surge);
        poseArm(1, spread, pitch, 13 + 6 * lift + 5 * surge);
        poses.popPose();
    }

    // The column grows up from the floor. Its lower sections stay within reach throughout the cast.
    private void drawColumn(float tick, float lift, float surge) {
        float height = 72 * lift;
        if (lift > 0 && lift < 1) {
            pivot(0, 24 + 48 * lift, 0);
            poses.scale(1, 2 * (1 - lift), 1);
            draw(BRIDGE);
            poses.popPose();
        }
        for (int i = 0; i < 6 && i * 12 < height; i++) {
            float h = Math.min(12, height - i * 12);
            float width = 1 - 0.07F * i + 0.035F * surge;
            pivot(0, i * 12, 0);
            poses.mulPose(Axis.YP.rotationDegrees((i % 2 == 0 ? 1 : -1) * 1.2F * tick + 21 * i));
            poses.scale(width, h / 12, width);
            draw(DRUM, i);
            draw(CONDUITS, i);
            poses.translate(0, 10 / 16F, 0);
            poses.scale(1.24F, 1, 1.24F);
            draw((i & 1) == 0 ? RING : BAND, i);
            poses.popPose();
        }
    }

    private void defeated(float tick) {
        float tremor = (1 - ease(tick, 0, 10)) * Mth.sin(tick * 1.7F);
        float buckle = ease(tick, 10, 28);
        float sink = ease(tick, 28, 46);
        float fold = ease(tick, 37, 49);
        float fade = ease(tick, 46, 64);
        powerDown = tick >= 10;
        if (tick < 46) quadruped(0, 0, sink, 1.12F * buckle, 46 * buckle + 6 * tremor);
        if (tick < 64) {
            pivot(0, 36 - 8 * buckle - 11 * sink - 40 * fade, 0);
            poses.mulPose(Axis.XP.rotationDegrees(29 * buckle + 18 * fold));
            poses.mulPose(Axis.ZP.rotationDegrees(7 * tremor - 12 * fold));
            cabin(-18 * fold, 25 * buckle, -1, false);
            poseArm(-1, 7 + 31 * fold, 24 * buckle + 39 * fold, 13);
            poseArm(1, 7 + 22 * fold, 37 * buckle + 36 * fold, 13);
            poses.popPose();
        }
        deathRing(tick);
    }

    private void deathRing(float tick) {
        if (tick >= 40 && tick < MountedPattern.duration(Move.DEFEATED)) {
            float size = 1.1F - .83F * ease(tick, 51, 69);
            pivot(0, -1 + 1.5F * (ease(tick, 40, 46) - ease(tick, 64, 70)), 0);
            poses.mulPose(Axis.YP.rotationDegrees(tick * 2));
            poses.scale(size, 1, size);
            draw(RING, 6);
            poses.popPose();
        }
    }

    void drawMount(float phase) {
        clock = phase;
        MountedAnimation.Pose source = phase >= 95 ? MountedAnimation.sample("SPLIT", phase)
                : phase < 64 ? MountedAnimation.sample("MOUNT_A", phase - 38)
                : MountedAnimation.sample("MOUNT_B", phase - 67);
        if (source != null) {
            int start = phase >= 95 ? 95 : phase < 64 ? 38 : 67;
            float dive = 1 - ease(phase, start, start + 4);
            if (phase < 95) dive += phase < 64 ? ease(phase, 61, 64) : ease(phase, 89, 92);
            float run = ease(phase, start, start + 6) * (1 - ease(phase, 105, 111));
            SourceSteed.draw(poses, sink, source, mire, motion, phase, run, dive, 0, 0, false, false, this::ground);
            return;
        }
        if (phase >= 95) {
            remount(phase);
            return;
        }
        // Both lanes emerge at different offsets before the first damaging hoofbeat.
        int start = phase < 64 ? 38 : 67;
        int launch = phase < 64 ? 50 : 78;
        float dive = 1 - ease(phase, start, start + 4)
                + (phase < 64 ? ease(phase, 62, 64) : ease(phase, 90, 92));
        float run = ease(phase, start + 6, start + 11);
        float rise = ease(phase, start, start + 4) - ease(phase, start + 4, launch - 2);
        float push = ease(phase, launch - 6, launch - 3) - ease(phase, launch - 2, launch + 1);
        quadruped((phase - launch) * 1.03F, run, dive, .49F * push, 12 * rise + 16 * push, .47F * rise, 0);
    }

    private static float saddleLoad(float phase) {
        return ease(phase, 112, 115) - ease(phase, 115, 127);
    }

    private static float saddleBuckle(float phase) {
        float braking = ease(phase, 103, 108) - ease(phase, 108, 114);
        return .32F * braking + (2F / 7) * saddleLoad(phase);
    }

    // Both renderers use this pose on either side of the handoff at phase 114.
    private void remount(float phase) {
        float duck = ease(phase, 99, 104) - ease(phase, 105, 110);
        float dive = 1 - ease(phase, 95, 99) + .26F * duck;
        float run = 1 - ease(phase, 105, 111);
        float buckle = saddleBuckle(phase);
        quadruped(phase * .88F, run, dive, buckle, 32 * buckle + 21 * duck);
    }

    private static float bob(float gait, float run) {
        return 1.2F * run * Mth.sin(gait * 2);
    }

    private void quadruped(float gait, float run, float dive) {
        quadruped(gait, run, dive, 0, 0);
    }

    private void quadruped(float gait, float run, float dive, float buckle, float nod) {
        quadruped(gait, run, dive, buckle, nod, 0, 0);
    }

    // Rear around the trailing mud. The withers, saddle and front legs follow the same arc.
    private void quadruped(float gait, float run, float dive, float buckle, float nod, float rear, float sideStep) {
        float axle = 24 + bob(gait, run) - 7 * buckle;
        float angle = rear * 38 * Mth.DEG_TO_RAD;
        float sway = Mth.sin(clock * Mth.TWO_PI / 30);
        float tip = Mth.sin((clock - 3) * Mth.TWO_PI / 30);
        float ripple = Mth.sin(clock * .22F);
        if (MountedPattern.split(move)) {
            // The separate mount uses action time. Crossfade to the rider's age without
            // interpolating the clocks themselves, which can differ by thousands of ticks.
            float phase = MountedPattern.phase(move, time);
            if (phase >= 114 && phase < 127) {
                float blend = ease(phase, 114, 127);
                sway = Mth.lerp(blend, Mth.sin(phase * Mth.TWO_PI / 30), sway);
                tip = Mth.lerp(blend, Mth.sin((phase - 3) * Mth.TWO_PI / 30), tip);
                ripple = Mth.lerp(blend, Mth.sin(phase * .22F), ripple);
            }
        }
        pivot(0, -48 * dive, 0);
        // The editor, shadow pass and distant models retain the solid block base.
        if (mire == null || !mire.contact(new Vector3f(0, axle + 11 * Mth.sin(angle), 11 * Mth.cos(angle) - 11),
                new Quaternionf().rotationX(-angle), run, dive, liftPixels)) {
            pivot(0, 0, 0);
            poses.scale(1 + .06F * ripple, axle / 24, 1 + .24F * run);
            draw(POOL);
            poses.popPose();
        }
        pivot(0, axle, -11);
        if (rear != 0) poses.mulPose(Axis.XP.rotation(-angle));
        poses.translate(0, 0, 11 / 16F);
        draw(FRAME);
        draw(SHELL);
        draw(PLATES);
        draw(GAUGES);
        airflow = Math.max(airflow, run);
        pivot(0, 5, -17);
        poses.mulPose(Axis.XP.rotationDegrees(23 + 32 * run + 20 * buckle + 5 * sway));
        poses.mulPose(Axis.ZP.rotationDegrees(9 * sway - 17 * sideStep * run));
        draw(TAIL);
        pivot(0, -10, 0);
        poses.mulPose(Axis.XP.rotationDegrees(-11 + 12 * run * Mth.sin(gait - 1)));
        poses.mulPose(Axis.ZP.rotationDegrees(14 * tip));
        draw(TAIL_TIP);
        poses.popPose();
        poses.popPose();
        pivot(0, 5, 15);
        poses.mulPose(Axis.YP.rotationDegrees(-13 * guard));
        // Let the withers slide forward as the horse draws back its head.
        float dip = 8 * run + 20 * dive + 5 * bob(gait, run) + nod + 18.75F * vent;
        if (dip < -5) poses.translate(0, 0, Math.min(4, (-5 - dip) * .16F) / 16);
        poses.mulPose(Axis.XP.rotationDegrees(Math.max(-5, dip)));
        poses.scale(1, 1, 1.48F);
        draw(NECK);
        draw(BROW);
        draw(FACE);
        draw(EYES);
        if (vent > 0) {
            poses.scale(1, 1, 1 + 0.035F * vent);
            draw(NOZZLE, -1, charged ? Tone.ICE : Tone.AMBER);
        }
        poses.popPose();
        poses.popPose();
        for (int side = -1; side <= 1; side += 2) {
            leg(side, axle + 22 * Mth.sin(angle), 22 * Mth.cos(angle) - 11, gait, run, sideStep, rear);
        }
        poses.popPose();
    }

    // Only the hoof and its links follow a tread. Never shift the root or the attack markers.
    private float ground(float x, float z) {
        if (level == null) return 0;
        double y = TrialSurface.height(level, root.x + (x * cosYaw - z * sinYaw) * SCALE / 16,
                root.z + (z * cosYaw + x * sinYaw) * SCALE / 16, root.y, root.y);
        // Reach a full step up or a 1.25-block drop in scaled model pixels.
        // Do not stretch a leg to the floor of a pit under the wide body.
        double delta = y - root.y;
        return Math.abs(delta) <= 2 ? Mth.clamp((float) (delta * 16 / SCALE), -10, 8) : 0;
    }

    // Opposite diagonals alternate. Two twelve-pixel links telescope only on a low tread.
    private void leg(int side, float axle, float z, float gait, float run, float lateral, float rear) {
        int index = side < 0 ? 0 : 1;
        float x = 4.75F * side;
        float step = gait + (side > 0 ? 0 : Mth.PI);
        float stepSize = 7 * run * Mth.sin(step);
        float stride = stepSize * (1 - Math.abs(lateral)) + 4 * rear;
        float across = stepSize * lateral;
        float foot = 4 * run * Math.max(0, Mth.cos(step)) + 16 * rear;
        float support = ground(x + across, z + stride) * (1 - rear);
        foot += Math.min(support, Math.max(0, axle - foot - 5));
        float drop = axle - (foot + 2);
        float spanSq = drop * drop + stride * stride;
        float stretch = Math.max(1, Mth.sqrt(spanSq + across * across) / 24);
        float tilt = (float) Math.asin(across / (24 * stretch));
        float bend = -Mth.sqrt(Math.max(0, (144 * stretch * stretch - across * across / 4)
                / Math.max(.01F, spanSq) - .25F));
        float kneeY = axle - drop / 2 + stride * bend;
        float kneeZ = z + stride / 2 + drop * bend;
        pivot(x, axle, z);
        poses.mulPose(Axis.XP.rotation((float) Math.atan2(z - kneeZ, axle - kneeY)));
        if (across != 0) poses.mulPose(Axis.ZP.rotation(tilt));
        if (stretch > 1) poses.scale(1, stretch, 1);
        draw(THIGH, index);
        poses.popPose();
        pivot(x + across / 2, kneeY, kneeZ);
        poses.mulPose(Axis.XP.rotation((float) Math.atan2(kneeZ - z - stride, kneeY - foot - 2)));
        if (across != 0) poses.mulPose(Axis.ZP.rotation(tilt));
        if (stretch > 1) poses.scale(1, stretch, 1);
        draw(SHIN, index);
        poses.popPose();
        pivot(x + across, foot, z + stride);
        if (motion != null) motion.hoof(poses, index, foot - support <= .5F, run);
        draw(FOOT, index);
        draw(TOE, index);
        poses.popPose();
    }
}
