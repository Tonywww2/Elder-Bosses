package com.tonywww.elder_bosses.checks.mixin;
import com.tonywww.elder_bosses.checks.ShaderCompatibilityClient;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import com.tonywww.elder_bosses.platforms.client.ClientIndicatorEvents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(value=ClientIndicatorEvents.class,remap=false)
public abstract class ShaderCheckPassMixin {
    @Inject(method="renderWorld",at=@At("HEAD"))
    private static void elderBosses$prepareShaderCheck(PoseStack poses,Camera camera,float partial,CallbackInfo ci) {
        ShaderCompatibilityClient.prepare();
        com.tonywww.elder_bosses.checks.ShaderPerformanceClient.beginFrame();
    }
    @Inject(method="renderWorld",at=@At("RETURN"))
    private static void elderBosses$shaderCheckPass(PoseStack poses,Camera camera,float partial,CallbackInfo ci) {
        com.tonywww.elder_bosses.checks.ShaderPerformanceClient.endFrame();
        ShaderCompatibilityClient.render(poses,camera,partial);
    }
}
