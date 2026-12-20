package com.tonywww.elder_bosses.client.render.mounted;

import static com.tonywww.elder_bosses.arena.MountedScale.SCALE;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tonywww.elder_bosses.combat.mounted.MountedPattern;
import com.tonywww.elder_bosses.combat.mounted.TrialMountEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;

public final class TrialMountRenderer extends EntityRenderer<TrialMountEntity> {
    public TrialMountRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(TrialMountEntity entity) {
        return TrialMesh.TEXTURE;
    }

    @Override
    public boolean shouldRender(TrialMountEntity entity, Frustum camera, double x, double y, double z) {
        // At charge speed the prediction may enter the frustum ahead of the last transport position.
        return super.shouldRender(entity, camera, x, y, z) || entity.shouldRender(x, y, z)
                && camera.isVisible(new AABB(entity.visualPosition(0), entity.visualPosition(1)).inflate(3 * SCALE));
    }

    @Override
    public void render(TrialMountEntity entity, float yaw, float partialTick, PoseStack poses,
                       MultiBufferSource buffers, int light) {
        float phase = entity.phase(partialTick);
        if (entity.isInvisible() || !MountedPattern.horseVisible(phase)) return;
        var root = entity.visualPosition(partialTick);
        MountedMire mire = MountedMire.prepare(entity, root, yaw, partialTick);
        MountedMotion motion = MountedMotion.prepare(entity, poses, partialTick);
        poses.pushPose();
        try {
            new TrialConstructModel(poses, buffers, light, OverlayTexture.NO_OVERLAY, entity,
                    root, partialTick, yaw, mire, motion).drawMount(phase);
        } finally {
            poses.popPose();
        }
        if (mire != null) mire.render(poses, buffers, light);
        if (motion != null) motion.render(buffers);
    }
}
