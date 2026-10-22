package com.tonywww.elder_bosses.checks.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import com.tonywww.elder_bosses.checks.ShaderCompatibilityClient;
import com.tonywww.elder_bosses.platforms.client.GreatRuneHaloRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=GreatRuneHaloRenderer.class,remap=false)
public abstract class ShaderCheckHaloMixin {
    @Unique private static Matrix4f elderBosses$haloModelView;
    @Inject(method="capture",at=@At("HEAD"))
    private static void elderBosses$checkHaloCapture(CallbackInfo ci) {ShaderCompatibilityClient.haloCapture();}
    @Inject(method="draw",at=@At("HEAD"))
    private static void elderBosses$checkHaloDraw(CallbackInfo ci) {ShaderCompatibilityClient.haloDraw();}
    @Inject(method="renderCaptured",at=@At("HEAD"))
    private static void elderBosses$beforeHaloReplay(CallbackInfo ci) {
        elderBosses$haloModelView=new Matrix4f(RenderSystem.getModelViewMatrix());ShaderCompatibilityClient.haloReplayBegin();
    }
    @Inject(method="renderCaptured",at=@At("RETURN"))
    private static void elderBosses$afterHaloReplay(CallbackInfo ci) {ShaderCompatibilityClient.haloRestore(elderBosses$haloModelView);}
}
