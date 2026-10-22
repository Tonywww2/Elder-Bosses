package com.tonywww.elder_bosses.checks.mixin;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import com.tonywww.elder_bosses.platforms.client.ClientIndicatorEvents;
import com.tonywww.elder_bosses.platforms.config.ElderBossesCommonConfig;
import com.tonywww.elder_bosses.client.vfx.*;
import com.tonywww.elder_bosses.client.indicator.ClientIndicatorRenderer;
import com.tonywww.elder_bosses.checks.ShaderPerformanceClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
@Mixin(value=ClientIndicatorEvents.class,remap=false)
public abstract class ShaderPerformancePassMixin {
    @Redirect(method="renderWorld",at=@At(value="INVOKE",target="Lcom/tonywww/elder_bosses/client/vfx/ClientBossVfxController;tick(Lnet/minecraft/client/Minecraft;)V"))
    private static void elderBosses$controller(net.minecraft.client.Minecraft minecraft) {
        var token=ShaderPerformanceClient.begin("controller");
        try {ClientBossVfxController.tick(minecraft);} finally {ShaderPerformanceClient.end(token);}
    }
    @Redirect(method="renderWorld",at=@At(value="INVOKE",target="Lcom/tonywww/elder_bosses/client/vfx/ClientConsortGravityDistortion;render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/Camera;JF)V"))
    private static void elderBosses$gravity(PoseStack poses,Camera camera,long tick,float partial) {
        var token=ShaderPerformanceClient.begin("gravity");
        try {ClientConsortGravityDistortion.render(poses,camera,tick,partial);} finally {ShaderPerformanceClient.end(token);}
    }
    @Redirect(method="renderWorld",at=@At(value="INVOKE",target="Lcom/tonywww/elder_bosses/client/vfx/ClientConsortEnergyRenderer;render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/Camera;JF)V"))
    private static void elderBosses$energy(PoseStack poses,Camera camera,long tick,float partial) {
        var token=ShaderPerformanceClient.begin("energy");
        try {ClientConsortEnergyRenderer.render(poses,camera,tick,partial);} finally {ShaderPerformanceClient.end(token);}
    }
    @Redirect(method="renderWorld",at=@At(value="INVOKE",target="Lcom/tonywww/elder_bosses/client/vfx/ClientConsortBladeTrails;render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/Camera;F)V"))
    private static void elderBosses$blade(PoseStack poses,Camera camera,float partial) {
        var token=ShaderPerformanceClient.begin("blade");
        try {ClientConsortBladeTrails.render(poses,camera,partial);} finally {ShaderPerformanceClient.end(token);}
    }
    @Redirect(method="renderWorld",at=@At(value="INVOKE",target="Lcom/tonywww/elder_bosses/client/vfx/ClientConsortSourceFfxRenderer;render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/Camera;JF)V"))
    private static void elderBosses$source_ffx(PoseStack poses,Camera camera,long tick,float partial) {
        var token=ShaderPerformanceClient.begin("source_ffx");
        try {ClientConsortSourceFfxRenderer.render(poses,camera,tick,partial);} finally {ShaderPerformanceClient.end(token);}
    }
    @Redirect(method="renderWorld",at=@At(value="INVOKE",target="Lcom/tonywww/elder_bosses/client/vfx/ClientConsortSourceEffects;render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/Camera;JF)V"))
    private static void elderBosses$source_effects(PoseStack poses,Camera camera,long tick,float partial) {
        var token=ShaderPerformanceClient.begin("source_effects");
        try {ClientConsortSourceEffects.render(poses,camera,tick,partial);} finally {ShaderPerformanceClient.end(token);}
    }
    @Redirect(method="renderWorld",at=@At(value="INVOKE",target="Lcom/tonywww/elder_bosses/client/vfx/ClientConsortHolyColumns;render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/Camera;JF)V"))
    private static void elderBosses$holy_columns(PoseStack poses,Camera camera,long tick,float partial) {
        var token=ShaderPerformanceClient.begin("holy_columns");
        try {ClientConsortHolyColumns.render(poses,camera,tick,partial);} finally {ShaderPerformanceClient.end(token);}
    }
    @Redirect(method="renderWorld",at=@At(value="INVOKE",target="Lcom/tonywww/elder_bosses/client/vfx/ClientMaleniaSkillEffects;render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/Camera;F)V"))
    private static void elderBosses$malenia_effects(PoseStack poses,Camera camera,float partial) {
        var token=ShaderPerformanceClient.begin("malenia_effects");
        try {ClientMaleniaSkillEffects.render(poses,camera,partial);} finally {ShaderPerformanceClient.end(token);}
    }
    @Redirect(method="renderWorld",at=@At(value="INVOKE",target="Lcom/tonywww/elder_bosses/client/vfx/ClientMaleniaWings;render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/Camera;F)V"))
    private static void elderBosses$wings(PoseStack poses,Camera camera,float partial) {
        var token=ShaderPerformanceClient.begin("wings");
        try {ClientMaleniaWings.render(poses,camera,partial);} finally {ShaderPerformanceClient.end(token);}
    }
    @Redirect(method="renderWorld",at=@At(value="INVOKE",target="Lcom/tonywww/elder_bosses/client/vfx/ClientMaleniaParryCue;render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/Camera;F)V"))
    private static void elderBosses$cue(PoseStack poses,Camera camera,float partial) {
        var token=ShaderPerformanceClient.begin("cue");
        try {ClientMaleniaParryCue.render(poses,camera,partial);} finally {ShaderPerformanceClient.end(token);}
    }
    @Redirect(method="renderWorld",at=@At(value="INVOKE",target="Lcom/tonywww/elder_bosses/client/vfx/ClientMaleniaParryFeedback;render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/Camera;F)V"))
    private static void elderBosses$feedback(PoseStack poses,Camera camera,float partial) {
        var token=ShaderPerformanceClient.begin("feedback");
        try {ClientMaleniaParryFeedback.render(poses,camera,partial);} finally {ShaderPerformanceClient.end(token);}
    }
    @Redirect(method="renderWorld",at=@At(value="INVOKE",target="Lcom/tonywww/elder_bosses/client/indicator/ClientIndicatorRenderer;render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/Camera;JFLcom/tonywww/elder_bosses/platforms/config/ElderBossesCommonConfig$IndicatorValues;)V"))
    private static void elderBosses$indicators(PoseStack poses,Camera camera,long tick,float partial,ElderBossesCommonConfig.IndicatorValues config) {
        var token=ShaderPerformanceClient.begin("indicators");
        try {ClientIndicatorRenderer.render(poses,camera,tick,partial,config);} finally {ShaderPerformanceClient.end(token);}
    }
}

