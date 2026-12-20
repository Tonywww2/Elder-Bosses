package com.tonywww.elder_bosses.client.render.mounted;

import static com.tonywww.elder_bosses.arena.MountedScale.SCALE;
import static com.tonywww.elder_bosses.client.render.mounted.TrialConstructModel.ease;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.tonywww.elder_bosses.client.render.mounted.TrialMesh.Part;
import com.tonywww.elder_bosses.client.render.mounted.TrialMesh.Tone;
import com.tonywww.elder_bosses.combat.mounted.MountedTrialEntity;
import com.tonywww.elder_bosses.combat.mounted.RelayPath;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** The thrown crescent uses the same mesh and grip transform as the held one. */
final class ThrownCleaver {
    static final float SIZE = (float) (RelayPath.RADIUS * 16 / (24 * SCALE));

    private ThrownCleaver() {}

    static void render(MountedTrialEntity actor, float tick, float partial, PoseStack poses,
                       MultiBufferSource buffers, int light, MountedMotion motion) {
        if (tick < RelayPath.LAUNCH || tick > RelayPath.CATCH) return;
        Vec3 centerPoint = actor.relayPosition(tick);
        boolean flying = RelayPath.active((int) Math.ceil(tick));
        TrialMesh.Sink mesh = TrialMesh.batch(buffers, light, OverlayTexture.NO_OVERLAY, motion);
        poses.pushPose();
        try {
            TrialConstructModel.align(poses, actor, centerPoint, partial, 0);
            if (flying && motion != null) {
                sparks(poses, mesh, actor, centerPoint, tick);
            }
            poses.scale(SCALE, SCALE, SCALE);
            draw(poses, mesh, actor.relayFacing(tick), tick);
        } finally {
            poses.popPose();
        }
    }

    static Quaternionf rotation(float tick) {
        float bank = ease(tick, RelayPath.LAUNCH, RelayPath.ARRIVE)
                - ease(tick, RelayPath.RETURN, RelayPath.CATCH);
        float spin = 360 * 3 * (tick - RelayPath.LAUNCH) / (RelayPath.CATCH - RelayPath.LAUNCH);
        return new Quaternionf().rotationX(32 * bank * Mth.DEG_TO_RAD).rotateZ((spin + 90) * Mth.DEG_TO_RAD);
    }

    static void draw(PoseStack poses, TrialMesh.Sink mesh, Vec3 forward, float tick) {
        poses.mulPose(Axis.YP.rotation((float) Math.atan2(forward.x, forward.z)));
        poses.mulPose(rotation(tick));
        poses.scale(SIZE, SIZE, SIZE);
        poses.translate(12 / 16F, 0, 0);
        mesh.emit(Part.CLEAVER, -1, Tone.ICE, poses);
    }

    private static void sparks(PoseStack poses, TrialMesh.Sink mesh, MountedTrialEntity actor, Vec3 centerPoint, float tick) {
        // Sample the previous arc directly, so a late tracker never connects the two routes.
        int start = tick < RelayPath.RETURN ? RelayPath.LAUNCH : RelayPath.RETURN;
        for (int i = 1; i <= 5; i++) {
            float sample = tick - i * 0.45F;
            if (sample < start) break;
            Vec3 point = actor.relayPosition(sample);
            float angle = tick * 0.61F + i * 2.4F;
            float scale = (1.45F - 0.2F * i) * SCALE;
            poses.pushPose();
            poses.translate(point.x - centerPoint.x + 0.45 * SCALE * Mth.sin(angle), point.y - centerPoint.y + 0.5 * SCALE * Mth.cos(angle),
                    point.z - centerPoint.z + 0.4 * SCALE * Mth.sin(angle * 2));
            poses.mulPose(Axis.ZP.rotation(angle));
            poses.scale(scale, scale, scale);
            mesh.emit(Part.SPARK, i, Tone.ICE, poses);
            poses.popPose();
        }
    }
}
