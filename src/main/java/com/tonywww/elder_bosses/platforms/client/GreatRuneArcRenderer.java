package com.tonywww.elder_bosses.platforms.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tonywww.elder_bosses.client.vfx.ClientShaderWorldPass;
import com.tonywww.elder_bosses.platforms.item.PlatformRuneArcData;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.client.ICurioRenderer;

/** Curios body decoration anchored to the animated torso, including crouching and swimming. */
public final class GreatRuneArcRenderer implements ICurioRenderer {
    // Humanoid model coordinates point down on Y and toward the back on positive Z.
    private static final double HALO_Y=-.08,HALO_BACK=.55;
    @Override public <T extends LivingEntity, M extends EntityModel<T>> void render(ItemStack stack,
            SlotContext context, PoseStack poses, RenderLayerParent<T, M> parent, MultiBufferSource buffers,
            int light, float limbSwing, float limbSwingAmount, float partial, float age, float yaw, float pitch) {
        if (ClientShaderWorldPass.renderingShadow()) return;
        if (context.cosmetic() || !context.visible() || context.index() != 0
                || !context.identifier().equals(com.tonywww.elder_bosses.platforms.compat.PlatformRuneArcCurio.SLOT)
                || context.entity().isInvisible()) return;
        var active = PlatformRuneArcData.active(stack);
        if (active.isEmpty()) return;
        poses.pushPose();
        try {
            if (parent.getModel() instanceof HumanoidModel<?> model) model.body.translateAndRotate(poses);
            poses.translate(0, HALO_Y, HALO_BACK);
            if (ClientShaderWorldPass.deferEntityEffects()) {
                GreatRuneHaloRenderer.capture(context.entity(),poses.last(),active,age);
            } else {
                GreatRuneHaloRenderer.drawDirect(poses.last(),active,age);
            }
        } catch(RuntimeException exception) {
            // Keep our entry point in future reports even if HotSpot omits a repeated exception's stack.
            throw new IllegalStateException("Great Rune halo render failed: entity="+context.entity().getType()
                    +", slot="+context.identifier()+", active="+active,exception);
        } finally { poses.popPose(); }
    }
}
