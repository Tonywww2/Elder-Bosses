package com.tonywww.elder_bosses.client.render.mounted;

import static com.tonywww.elder_bosses.arena.MountedScale.SCALE;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.tonywww.elder_bosses.client.vfx.ClientShaderWorldPass;
import com.tonywww.elder_bosses.client.vfx.ConsortSourceShader;
import com.tonywww.elder_bosses.combat.mounted.MountedTrialEntity;
import com.tonywww.elder_bosses.platforms.client.PlatformVertexConsumer;
import com.tonywww.elder_bosses.platforms.config.ElderBossesCommonConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Shallow banks of mist outside the fighting disk. No terrain queries or particles. */
final class MountedArenaVeil {
    private static final int SIDES = 96;
    private static final float TAU = (float) (2 * Math.PI);
    private static final float OUTER = 35.6F * SCALE;
    private static final float[] X = new float[SIDES];
    private static final float[] Z = new float[SIDES];
    private static final int[] COLOR = {
            0x635e70, 0x716b7f, 0x92869c, 0x756d80, // ground
            0x787284, 0xaba2b1, 0x968ca4, 0xb8b1bf, // rolling mist
            0xbb8461, 0xdfac80 // broken copper reflections
    };
    private static final int[][] FISSURE = new int[61][COLOR.length];

    static {
        int[] quiet = {0x352d48, 0x49455e, 0x817c98, 0x66567d, 0x726587, 0x907ca1, 0x9781aa, 0xd8bee7, 0xbe9cdd, 0xe3d5fc};
        int[] frost = {0x253352, 0x344864, 0x698ea8, 0x45597f, 0x526f96, 0x829cc6, 0x88b6d3, 0xc5d6ff, 0x89cbea, 0xb3e5fe};
        for (int step = 0; step < FISSURE.length; step++) {
            for (int k = 0; k < COLOR.length; k++) {
                for (int shift = 0; shift <= 16; shift += 8) {
                    int channel = ((quiet[k] >> shift & 255) * (60 - step) + (frost[k] >> shift & 255) * step) / 60;
                    FISSURE[step][k] |= channel << shift;
                }
            }
        }
        for (int i = 0; i < SIDES; i++) {
            X[i] = Mth.sin(i * TAU / SIDES);
            Z[i] = Mth.cos(i * TAU / SIDES);
        }
    }

    private MountedArenaVeil() {}

    static boolean inView(MountedTrialEntity actor, Frustum camera, double x, double y, double z) {
        if ((actor.arenaVeil(0) <= 0 && actor.arenaVeil(1) <= 0) || ClientShaderWorldPass.renderingShadow()) {
            return false;
        }
        var cfg = ElderBossesCommonConfig.VALUES.indicators();
        Vec3 c = actor.arena();
        return cfg.enabled() && nearby(c, x, y, z, cfg.renderDistance())
                && camera.isVisible(new AABB(c.x - OUTER, c.y, c.z - OUTER, c.x + OUTER, c.y + 3 * SCALE, c.z + OUTER));
    }

    private static boolean nearby(Vec3 c, double x, double y, double z, double range) {
        double dx = c.x - x, dz = c.z - z;
        double far = OUTER + range, near = Math.max(0, MountedTrialEntity.ARENA_RADIUS - range);
        double distanceSq = dx*dx + dz*dz;
        return distanceSq >= near*near && distanceSq <= far*far && Math.abs(c.y - y) <= range + 3 * SCALE;
    }

    static void render(MountedTrialEntity actor, float partial, PoseStack stack, MultiBufferSource buffers) {
        float fade = actor.arenaVeil(partial);
        if (fade <= 0 || ClientShaderWorldPass.renderingShadow()) return;
        var cfg = ElderBossesCommonConfig.VALUES.indicators();
        Vec3 c = actor.arena();
        Vec3 eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        if (!cfg.enabled() || !nearby(c, eye.x, eye.y, eye.z, cfg.renderDistance())) return;

        // Reuse the vanilla, depth-tested colour batch shared by the moving fields.
        // The entity renderer owns the batch and no state changes survive this call.
        stack.pushPose();
        try {
            stack.translate(c.x - Mth.lerp(partial, actor.xOld, actor.getX()),
                    c.y - Mth.lerp(partial, actor.yOld, actor.getY()) + Mth.clamp(cfg.surfaceOffset(), 0.015, 0.08),
                    c.z - Mth.lerp(partial, actor.zOld, actor.getZ()));
            VertexConsumer out = buffers.getBuffer(ConsortSourceShader.SWORD_RIBBON);
            float time = ((actor.level().getGameTime() % 2400) + partial) * TAU / 2400;
            int stride = cfg.maxSegmentsPerShape() >= SIDES ? 1 : cfg.maxSegmentsPerShape() >= 48 ? 2 : 3;
            // Even the midpoint of the longest chord must lie outside the combat disk.
            float inner = (float) ((MountedTrialEntity.ARENA_RADIUS + 0.025) / Math.cos(stride * Math.PI / SIDES));
            int[] palette = actor.fissureRotation() == null ? COLOR : FISSURE[Math.round(actor.ghostLight(partial) * 60)];
            draw(stack.last(), out, eye.subtract(c), cfg.renderDistance() * cfg.renderDistance(),
                    fade * (float) cfg.opacity(), time, stride, inner, palette);
        } finally {
            stack.popPose();
        }
    }

    private static void draw(PoseStack.Pose pose, VertexConsumer out, Vec3 eye, double rangeSq,
                             float strength, float time, int stride, float inner, int[] palette) {
        Slice a = new Slice(), b = new Slice();
        // Both ends of a segment need to fade when its midpoint approaches the camera.
        double halfChord = OUTER * Math.sin(stride * Math.PI / SIDES);
        double nearSq = halfChord * halfChord;
        a.sample(0, eye, nearSq, rangeSq, strength, time, inner);
        for (int i = stride; i <= SIDES; i += stride) {
            b.sample(i % SIDES, eye, nearSq, rangeSq, strength, time, inner);
            for (int k = 0; k < COLOR.length - 1; k++) {
                if (k == 3 || k == 7) continue; // Separate the floor, mist and reflections.
                if ((a.alpha[k] | a.alpha[k + 1] | b.alpha[k] | b.alpha[k + 1]) == 0) continue;
                a.emit(out, pose, k, palette[k]);
                b.emit(out, pose, k, palette[k]);
                b.emit(out, pose, k + 1, palette[k + 1]);
                a.emit(out, pose, k + 1, palette[k + 1]);
            }
            Slice tmp = a;
            a = b;
            b = tmp;
        }
    }

    /** Two scratch profiles shared by all segments of this draw, never by different worlds. */
    private static final class Slice {
        private final float[] radius = new float[COLOR.length];
        private final float[] height = new float[COLOR.length];
        private final int[] alpha = new int[COLOR.length];
        private float x, z;

        void sample(int i, Vec3 eye, double nearSq, double rangeSq, float strength, float time, float inner) {
            x = X[i];
            z = Z[i];
            // Fade the nearest patch before the camera clips through it, not the entire perimeter.
            double projected = Mth.clamp(eye.x * x + eye.z * z, inner, OUTER);
            double dx = eye.x - x * projected, dz = eye.z - z * projected;
            double dy = eye.y - Mth.clamp(eye.y, 0, 3 * SCALE);
            double distanceSq = dx*dx + dy*dy + dz*dz;
            float visible = strength * smooth((distanceSq - nearSq) / 18) * smooth((1 - distanceSq / rangeSq) * 4);
            float angle = i * TAU / SIDES;
            float swell = Mth.sin(5 * angle - 4 * time);
            float eddy = Mth.sin(9 * angle + 7 * time + 0.8F * swell);
            float drift = 0.38F * swell + 0.22F * eddy;
            float bank = 0.64F + 0.22F * swell + 0.14F * Mth.cos(13 * angle - 9 * time);
            float sheen = Math.max(0, Mth.cos(7 * angle + 3 * time) + 0.32F * eddy - 0.55F);

            point(0, inner, 0, 0);
            point(1, (31.8F + drift) * SCALE, 0.015F, visible * (17 + 7 * eddy));
            point(2, (33.9F - drift) * SCALE, 0.032F, visible * (32 + 20 * bank));
            point(3, OUTER, 0.04F, 0);

            point(4, (31.6F - drift) * SCALE, 0.05F, 0);
            point(5, (33.1F + drift) * SCALE, 0.12F + bank * 0.21F, visible * bank * 54);
            point(6, (34.7F + drift) * SCALE, 0.37F + bank * 0.59F, visible * bank * 33);
            point(7, OUTER, 0.86F + bank * 1.29F + 0.23F * eddy, 0);

            // Thin flecks appear in disconnected eddies, never as a continuous damage ring.
            point(8, (30.92F + drift) * SCALE, 0.044F, visible * sheen * 118);
            point(9, (31.04F + drift) * SCALE, 0.048F, visible * sheen * 53);
        }

        private static float smooth(double value) {
            float f = (float) Mth.clamp(value, 0.0, 1.0);
            return f*f*(3 - 2*f);
        }

        private void point(int i, float r, float y, float opacity) {
            radius[i] = r;
            height[i] = y * SCALE;
            alpha[i] = Math.round(opacity);
        }

        private void emit(VertexConsumer out, PoseStack.Pose pose, int i, int rgb) {
            PlatformVertexConsumer.addPositionColor(out, pose, x * radius[i], height[i], z * radius[i],
                    rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, alpha[i]);
        }
    }
}
