package com.tonywww.elder_bosses.client.render.region.guard;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tonywww.elder_bosses.platforms.PlatformResourceLocation;
import com.tonywww.elder_bosses.region.guard.GuardKind;
import com.tonywww.elder_bosses.region.guard.RegionGuardEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public final class RegionGuardRenderer extends GeoEntityRenderer<RegionGuardEntity> {
    public RegionGuardRenderer(EntityRendererProvider.Context context, GuardKind kind) {
        super(context, new Model(kind.id()));
        shadowRadius = kind.width() * .57F;
    }

    @Override protected float getDeathMaxRotation(RegionGuardEntity guard) { return 0; }

    @Override public boolean shouldRender(RegionGuardEntity guard, Frustum frustum, double x, double y, double z) {
        if (super.shouldRender(guard, frustum, x, y, z)) return true;
        if (!guard.shouldRender(x, y, z)) return false;
        var move = guard.moveInProgress();
        return move != null && frustum.isVisible(guard.getBoundingBox().inflate(move.reach + 2))
                || guard.anchor().isPresent() && frustum.isVisible(guard.getBoundingBox().inflate(20));
    }

    @Override public void render(RegionGuardEntity guard, float yaw, float partialTick,
                                 PoseStack poses, MultiBufferSource buffers, int light) {
        super.render(guard, yaw, partialTick, poses, buffers, light);
        if (guard.isAlive() && (guard.moveInProgress() != null || guard.anchor().isPresent())) {
            GuardMarks.render(guard, partialTick, poses.last(), buffers);
        }
    }

    private static final class Model extends GeoModel<RegionGuardEntity> {
        private final ResourceLocation model, texture, animation;

        Model(String id) {
            model = PlatformResourceLocation.id("geo/region/" + id + ".geo.json");
            texture = PlatformResourceLocation.id("textures/entity/region/" + id + ".png");
            animation = PlatformResourceLocation.id("animations/region/" + id + ".animation.json");
        }

        @Override public ResourceLocation getModelResource(RegionGuardEntity entity) { return model; }
        @Override public ResourceLocation getTextureResource(RegionGuardEntity entity) { return texture; }
        @Override public ResourceLocation getAnimationResource(RegionGuardEntity entity) { return animation; }
    }
}
