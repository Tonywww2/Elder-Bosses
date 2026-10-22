package com.tonywww.elder_bosses.mixin;

import com.tonywww.elder_bosses.client.vfx.ClientShaderWorldPass;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class BossShaderWorldPassMixin {
    @Inject(method="renderLevel",at=@At("HEAD"))
    private void elderBosses$beginWorldEffects(CallbackInfo ci) {ClientShaderWorldPass.beginWorld();}

    @Inject(method="renderLevel",at=@At("RETURN"))
    private void elderBosses$clearWorldEffects(CallbackInfo ci) {ClientShaderWorldPass.clear();}

    // This invocation has completed the shader pack's final world composite,
    // while Minecraft has not yet cleared world depth for first-person hands.
    //? if forge {
    @Inject(method="renderLevel",at=@At(value="INVOKE",target="Lnet/minecraft/client/renderer/LevelRenderer;renderLevel(Lcom/mojang/blaze3d/vertex/PoseStack;FJZLnet/minecraft/client/Camera;Lnet/minecraft/client/renderer/GameRenderer;Lnet/minecraft/client/renderer/LightTexture;Lorg/joml/Matrix4f;)V",shift=At.Shift.AFTER))
    //?} else {
    /*@Inject(method="renderLevel",at=@At(value="INVOKE",target="Lnet/minecraft/client/renderer/LevelRenderer;renderLevel(Lnet/minecraft/client/DeltaTracker;ZLnet/minecraft/client/Camera;Lnet/minecraft/client/renderer/GameRenderer;Lnet/minecraft/client/renderer/LightTexture;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;)V",shift=At.Shift.AFTER))
    *///?}
    private void elderBosses$finishWorldEffects(CallbackInfo ci) {ClientShaderWorldPass.finishWorld();}
}
