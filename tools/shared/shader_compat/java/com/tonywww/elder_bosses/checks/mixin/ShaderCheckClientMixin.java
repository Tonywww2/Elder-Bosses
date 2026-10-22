package com.tonywww.elder_bosses.checks.mixin;
import com.tonywww.elder_bosses.checks.ShaderCompatibilityClient;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(Minecraft.class)
public abstract class ShaderCheckClientMixin {
    @Inject(method="tick",at=@At("RETURN"))
    private void elderBosses$shaderCheck(CallbackInfo ci) {ShaderCompatibilityClient.tick();}
}
