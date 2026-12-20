package com.tonywww.elder_bosses.client.render.mounted;

import static com.tonywww.elder_bosses.arena.MountedScale.SCALE;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.tonywww.elder_bosses.arena.FissureSkylight;
import com.tonywww.elder_bosses.client.vfx.ClientShaderWorldPass;
import com.tonywww.elder_bosses.client.vfx.ConsortSourceShader;
import com.tonywww.elder_bosses.combat.mounted.MountedPattern.Move;
import com.tonywww.elder_bosses.combat.mounted.MountedTrialEntity;
import com.tonywww.elder_bosses.platforms.client.PlatformVertexConsumer;
import com.tonywww.elder_bosses.platforms.config.ElderBossesCommonConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Thin sheets of light and drifting mineral dust high above the playable surface. */
final class FissureLight {
    private FissureLight() {}

    static boolean visible(MountedTrialEntity actor, Frustum camera, double x, double y, double z) {
        if (actor.fissureRotation() == null || ClientShaderWorldPass.renderingShadow()) return false;
        var cfg = ElderBossesCommonConfig.VALUES.skillVfx();
        var c = actor.arena();
        return cfg.enabled() && c.distanceToSqr(x, y, z) < cfg.renderDistance() * cfg.renderDistance()
                && camera.isVisible(new AABB(c.x - 24 * SCALE, c.y + 6 * SCALE, c.z - 24 * SCALE,
                        c.x + 24 * SCALE, c.y + 41 * SCALE, c.z + 24 * SCALE));
    }

    static void render(MountedTrialEntity actor, float partial, PoseStack poses, MultiBufferSource buffers) {
        if (actor.fissureRotation() == null || ClientShaderWorldPass.renderingShadow()) return;
        var cfg = ElderBossesCommonConfig.VALUES.skillVfx();
        if (!cfg.enabled()) return;
        Vec3 c = actor.arena();
        Vec3 eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().subtract(c);
        float fade = Mth.clamp((float) (1 - eye.lengthSqr() / (cfg.renderDistance() * cfg.renderDistance())) * 3, 0, 1);
        if (actor.moveKind() == Move.DEFEATED) fade *= 1 - TrialConstructModel.ease(actor.moveTick(partial), 10, 66);
        if (fade <= 0) return;
        float turn = switch (actor.fissureRotation()) {
            case NONE -> 0;
            case CLOCKWISE_90 -> -Mth.HALF_PI;
            case CLOCKWISE_180 -> Mth.PI;
            case COUNTERCLOCKWISE_90 -> Mth.HALF_PI;
        };
        eye = eye.yRot(-turn);
        float time = ((actor.level().getGameTime() % 2400) + partial) / 2400F;
        float ghost = actor.ghostLight(partial);
        int motes = Math.min(24, cfg.particleBudgetPerBossPerTick());
        poses.pushPose();
        try {
            poses.translate(c.x - Mth.lerp(partial, actor.xOld, actor.getX()),
                    c.y - Mth.lerp(partial, actor.yOld, actor.getY()),
                    c.z - Mth.lerp(partial, actor.zOld, actor.getZ()));
            poses.mulPose(Axis.YP.rotation(turn));
            VertexConsumer out = buffers.getBuffer(ConsortSourceShader.SWORD_RIBBON);
            for (int i = 0; i < FissureSkylight.WINDOWS.size(); i++) {
                BlockPos window = FissureSkylight.WINDOWS.get(i);
                float x = window.getX(), z = window.getZ(), top = window.getY();
                float dx = (float) eye.x - x, dz = (float) eye.z - z;
                float distance = Mth.sqrt(dx * dx + dz * dz);
                float strength = fade * Mth.clamp((distance - 3) * .25F, 0, 1);
                if (strength == 0) continue;
                // Rotate the cross-section toward the observer, leaving the aperture and fall direction fixed.
                float rx = dz / distance, rz = -dx / distance;
                float pulse = Mth.sin(time * Mth.TWO_PI * 7 + 1.6F * i);
                float width = (1.4F + (i % 3) * .32F + .09F * pulse) * SCALE;
                int alpha = Math.round(strength * (24 + 4 * pulse + 9 * ghost));
                float bottom = (7 + i % 3 * 2) * SCALE;
                float drop = top - bottom;
                int red = (int) (192 - 50 * ghost), green = (int) (176 + 33 * ghost);
                // Two soft edges share the central ridge. Subdivide to avoid a hard diagonal fade.
                for (int band = 0; band < 4; band++) {
                    float a = band * .25F, b = a + .25F;
                    float ax = x + 3*a*SCALE, ay = top - drop*a, az = z + a*SCALE;
                    float bx = x + 3*b*SCALE, by = top - drop*b, bz = z + b*SCALE;
                    for (int side = -1; side <= 1; side += 2) {
                        float wa = width * side * (.54F + 1.46F*a);
                        float wb = width * side * (.54F + 1.46F*b);
                        vertex(out, poses, ax, ay, az, red, green, Math.round(alpha * (1-a)));
                        vertex(out, poses, ax + rx*wa, ay, az + rz*wa, red, green, 0);
                        vertex(out, poses, bx + rx*wb, by, bz + rz*wb, red, green, 0);
                        vertex(out, poses, bx, by, bz, red, green, Math.round(alpha * (1-b)));
                    }
                }
                for (int n = i; n < motes; n += FissureSkylight.WINDOWS.size()) {
                    float p = (time * (8 + n % 4) + .618034F * n) % 1;
                    float drift = width * Mth.sin(Mth.TWO_PI * (time * 5 + n * .31F));
                    float px = x + 3*p*SCALE + rx*drift, py = top - drop*p, pz = z + p*SCALE + rz*drift;
                    int light = Math.round(strength * (95 + 36 * ghost) * 4*p*(1-p));
                    float s = .027F + .012F * (n % 3);
                    vertex(out, poses, px - rx*s, py - s, pz - rz*s, red, green, light);
                    vertex(out, poses, px - rx*s, py + s, pz - rz*s, red, green, light);
                    vertex(out, poses, px + rx*s, py + s, pz + rz*s, red, green, light);
                    vertex(out, poses, px + rx*s, py - s, pz + rz*s, red, green, light);
                }
            }
        } finally {
            poses.popPose();
        }
    }

    private static void vertex(VertexConsumer out, PoseStack poses, float x, float y, float z, int red, int green, int alpha) {
        PlatformVertexConsumer.addPositionColor(out, poses.last(), x, y, z, red, green, 252, alpha);
    }
}
