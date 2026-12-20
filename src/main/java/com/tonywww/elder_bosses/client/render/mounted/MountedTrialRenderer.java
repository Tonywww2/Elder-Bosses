package com.tonywww.elder_bosses.client.render.mounted;

import static com.tonywww.elder_bosses.arena.MountedScale.SCALE;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tonywww.elder_bosses.client.vfx.ClientShaderWorldPass;
import com.tonywww.elder_bosses.combat.mounted.MountedPattern;
import com.tonywww.elder_bosses.combat.mounted.MountedPattern.Move;
import com.tonywww.elder_bosses.combat.mounted.MountedRanges.Key;
import com.tonywww.elder_bosses.combat.mounted.MountedTechnique;
import com.tonywww.elder_bosses.combat.mounted.MountedTrialEntity;
import com.tonywww.elder_bosses.platforms.config.ElderBossesCommonConfig;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class MountedTrialRenderer extends EntityRenderer<MountedTrialEntity> {
    private final WeakHashMap<MountedTrialEntity, MountedAnimation.Transition> transitions = new WeakHashMap<>();

    public MountedTrialRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0.82F * SCALE;
    }

    @Override
    public ResourceLocation getTextureLocation(MountedTrialEntity entity) {
        return TrialMesh.TEXTURE;
    }

    @Override
    public boolean shouldRender(MountedTrialEntity entity, Frustum camera, double x, double y, double z) {
        if (super.shouldRender(entity, camera, x, y, z)) return true;
        if (MountedArenaVeil.inView(entity, camera, x, y, z)) return true;
        if (FissureLight.visible(entity, camera, x, y, z)) return true;
        if (MountedMire.inView(entity, camera, x, y, z)) return true;
        Move move = entity.moveKind();
        // Keep the outside edge of a wave visible when its emitter is behind the camera.
        if (!entity.shouldRender(x, y, z)) return false;
        if (move == Move.GALLOP || move == Move.WHEEL) {
            return camera.isVisible(entity.getBoundingBox().inflate(5 * SCALE));
        }
        if (move == Move.IDLE || move == Move.APPROACH || move == Move.STAGGER
                || move == Move.DORMANT || move == Move.LEASH) {
            return camera.isVisible(entity.getBoundingBox().inflate(2.5 * SCALE, 1.5 * SCALE, 2.5 * SCALE));
        }
        if (move == Move.LANDING) {
            return !entity.isInvisible() && camera.isVisible(new AABB(entity.visualPosition(0),
                    entity.visualPosition(1)).inflate(1.5 * SCALE, 3.5 * SCALE, 1.5 * SCALE));
        }
        // Until touchdown the rider may be outside the crossed charge lanes around the landing point.
        if (MountedPattern.split(move) && entity.moveTick(0) < 28
                && camera.isVisible(new AABB(entity.visualPosition(0), entity.visualPosition(1))
                        .inflate(5 * SCALE, 6 * SCALE, 5 * SCALE))) return true;
        Vec3 center = entity.center();
        double floor = entity.arena().y;
        var ranges = entity.hitboxes();
        var first = ranges.strike(move, 0);
        if (move == Move.RELAY || MountedTechnique.travels(move)) {
            // A throw may start and finish on opposite edges of the expanded court.
            // Include both endpoints, the side bend and the rotating blade.
            double padding = 5 * SCALE;
            if (move == Move.RELAY) {
                padding = Math.max(ranges.relayRadius(false), ranges.relayRadius(true)) + 5 * SCALE;
                if (camera.isVisible(laneBounds(entity.relayOrigin(), entity.aim(), floor, padding))) return true;
            } else if (first != null) {
                padding += first.radius();
                if (move == Move.RUSH_THROW) padding = Math.max(padding, ranges.get(Key.STOMP_RADIUS) + 3 * SCALE);
            }
            return camera.isVisible(laneBounds(center, entity.aim(), floor, padding));
        }
        double radius = SCALE * switch (move) {
            case PULSE, FAN -> 32;
            case UNDERTOW -> 26;
            case SPLIT, SHORT_SPLIT -> 13;
            default -> 6;
        };
        for (var hit = first; hit != null; hit = ranges.strike(move, hit.end())) {
            // CRUSH starts as a sector and ends as a long line. Either can be in view.
            if (hit.line()) {
                Vec3 end = center.add(entity.forward().scale(hit.reach()));
                double padding = Math.max(3 * SCALE, hit.radius() + 1);
                if (camera.isVisible(laneBounds(center, end, floor, padding))) return true;
            }
            radius = Math.max(radius, hit.radius() + 1);
        }
        if (MountedPattern.split(move)) {
            radius = Math.max(radius, Math.max(ranges.get(Key.SPLIT_IMPACT_RADIUS), ranges.get(Key.FINISH_RADIUS)));
            radius = Math.max(radius, 11 * SCALE + Math.max(ranges.get(Key.CHARGE_RADIUS), ranges.get(Key.ROLL_RADIUS)));
        }
        return camera.isVisible(new AABB(center.x - radius, floor - MountedTrialEntity.ARENA_HEIGHT, center.z - radius,
                center.x + radius, floor + MountedTrialEntity.ARENA_HEIGHT + 9 * SCALE, center.z + radius));
    }

    // A warning can dip below both endpoints when a lane crosses a valley.
    private static AABB laneBounds(Vec3 start, Vec3 end, double floor, double padding) {
        double h = MountedTrialEntity.ARENA_HEIGHT;
        return new AABB(start.x, floor - h, start.z, end.x, floor + h, end.z).inflate(padding, 6 * SCALE, padding);
    }

    @Override
    public void render(MountedTrialEntity entity, float yaw, float partialTick, PoseStack poses,
                       MultiBufferSource buffers, int light) {
        MountedArenaVeil.render(entity, partialTick, poses, buffers);
        FissureLight.render(entity, partialTick, poses, buffers);
        Move move = entity.moveKind();
        float tick = entity.moveTick(partialTick);
        shadowRadius = 0.82F * SCALE * (move == Move.DEFEATED ? 1 - TrialConstructModel.ease(tick, 28, 64) : 1);
        MountedMotion motion = MountedMotion.prepare(entity, poses, partialTick);
        if (move == Move.RELAY && entity.isAlive()) {
            ThrownCleaver.render(entity, tick, partialTick, poses, buffers, light, motion);
        }
        if (!entity.isInvisible()) {
            var transition = transitions.computeIfAbsent(entity, ignored -> new MountedAnimation.Transition());
            yaw = transition.advance(move, tick, facing(entity, tick, yaw), entity.level().getGameTime() + (double) partialTick);
            Vec3 root = entity.visualPosition(partialTick);
            MountedMire mire = MountedMire.prepare(entity, root, yaw, partialTick);
            poses.pushPose();
            try {
                int overlay = OverlayTexture.pack(0.0F, entity.hurtTime > 0 && move != Move.DEFEATED);
                new TrialConstructModel(poses, buffers, light, overlay, entity, root,
                        partialTick, yaw, mire, motion).drawRider(TrialPoseInput.capture(entity, partialTick), tick,
                        entity.tickCount + partialTick, showGauge(entity), transition);
            } finally {
                poses.popPose();
            }
            if (mire != null) mire.render(poses, buffers, light);
        }
        if (motion != null) motion.render(buffers);
        // Submit warnings above the raised, depth-writing mud and its transparent ripples.
        MountedFields.render(entity, partialTick, poses, buffers);
        super.render(entity, yaw, partialTick, poses, buffers, light);
    }

    private static float facing(MountedTrialEntity entity, float tick, float entityYaw) {
        Move move = entity.moveKind();
        if (move == Move.RELAY) return angle(entity.relayFacing(tick));
        if (move == Move.IDLE || move == Move.APPROACH || move == Move.GALLOP) return entityYaw;
        if (move == Move.WHEEL) return angle(MountedTechnique.wheelFacing(entity.initialFacing(), entity.forward(), tick));
        float target = angle(entity.forward());
        int start = 0, end;
        switch (move) {
            case INTRO -> {
                start = 5;
                end = 19;
            }
            case TURN, ORBIT, RETREAT -> end = MountedPattern.duration(move);
            case COUNTER, WIDE_COUNTER, REVERSE_SWEEP -> end = MountedTechnique.strike(move, 0).start() - 2;
            case WHIRL -> {
                start = MountedTechnique.strike(move, 0).end();
                if (tick < start) return target;
                end = MountedTechnique.strike(move, start).start() - 3;
            }
            default -> { return target; }
        }
        return Mth.rotLerp(TrialConstructModel.ease(tick, start, end), angle(entity.initialFacing()), target);
    }

    private static float angle(Vec3 forward) {
        return (float) Math.toDegrees(Math.atan2(-forward.x, forward.z));
    }

    private static boolean showGauge(MountedTrialEntity entity) {
        if (!entity.isAlive() || (entity.moveKind() != Move.STAGGER
                && entity.strain() <= 0 && !entity.staggerProtected()) || ClientShaderWorldPass.renderingShadow()) {
            return false;
        }
        var cfg = ElderBossesCommonConfig.VALUES.indicators();
        return cfg.enabled() && Minecraft.getInstance().gameRenderer.getMainCamera().getPosition()
                .distanceToSqr(entity.position()) <= cfg.renderDistance() * cfg.renderDistance();
    }
}
