package com.tonywww.elder_bosses.platforms.client;

import com.tonywww.elder_bosses.ElderBosses;
import com.tonywww.elder_bosses.client.indicator.ClientIndicatorRenderer;
import com.tonywww.elder_bosses.client.state.ClientIndicatorStateStore;
import com.tonywww.elder_bosses.client.vfx.ClientBossVfxController;
import com.tonywww.elder_bosses.client.vfx.ClientConsortEnergyRenderer;
import com.tonywww.elder_bosses.client.vfx.ClientConsortBladeTrails;
import com.tonywww.elder_bosses.platforms.config.ElderBossesCommonConfig;
import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import com.tonywww.elder_bosses.client.vfx.ClientShaderWorldPass;
//? if forge {
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
//?} else {
/*import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
*///?}

//? if forge {
@Mod.EventBusSubscriber(modid = ElderBosses.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
//?} else {
/*@EventBusSubscriber(modid = ElderBosses.MOD_ID, bus = EventBusSubscriber.Bus.GAME, value = Dist.CLIENT)
*///?}
public final class ClientIndicatorEvents {
    private ClientIndicatorEvents() {
    }

    @SubscribeEvent
    public static void renderIndicators(RenderLevelStageEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS
                || minecraft.level == null) {
            return;
        }
        //? if forge {
        float partialTick = event.getPartialTick();
        org.joml.Matrix4f projection=com.mojang.blaze3d.systems.RenderSystem.getProjectionMatrix();
        //?} else {
        /*float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(true);
        org.joml.Matrix4f projection=event.getProjectionMatrix();
        *///?}
        // NeoForge already applies the camera rotation to RenderSystem's model-view stack.
        // Its stage pose is local/identity; inserting getModelViewMatrix here rotates the scene twice.
        PoseStack poses=event.getPoseStack();
        ClientShaderWorldPass.submit(poses,event.getCamera(),partialTick,projection);
    }

    public static void renderWorld(PoseStack poses,Camera camera,float partialTick) {
        Minecraft minecraft=Minecraft.getInstance();
        if(minecraft.level==null) return;
        GreatRuneHaloRenderer.renderCaptured();
        ClientBossVfxController.tick(minecraft);
        com.tonywww.elder_bosses.client.vfx.ClientConsortArenaOutline.render(poses,camera,minecraft.level.getGameTime(),partialTick);
        com.tonywww.elder_bosses.client.vfx.ClientConsortGravityDistortion.render(poses, camera, minecraft.level.getGameTime(), partialTick);
        ClientConsortEnergyRenderer.render(poses, camera, minecraft.level.getGameTime(), partialTick);
        ClientConsortBladeTrails.render(poses, camera, partialTick);
        com.tonywww.elder_bosses.client.vfx.ClientConsortSourceFfxRenderer.render(poses,camera,minecraft.level.getGameTime(),partialTick);
        com.tonywww.elder_bosses.client.vfx.ClientConsortSourceEffects.render(poses,camera,minecraft.level.getGameTime(),partialTick);
        com.tonywww.elder_bosses.client.vfx.ClientConsortHolyColumns.render(poses,camera,minecraft.level.getGameTime(),partialTick);
        com.tonywww.elder_bosses.client.vfx.ClientConsortGreatLight.render(poses,camera,minecraft.level.getGameTime(),partialTick);
        com.tonywww.elder_bosses.client.vfx.ClientMaleniaSkillEffects.render(poses, camera, partialTick);
        com.tonywww.elder_bosses.client.vfx.ClientMaleniaWings.render(poses, camera, partialTick);
        com.tonywww.elder_bosses.client.vfx.ClientMaleniaParryCue.render(poses, camera, partialTick);
        com.tonywww.elder_bosses.client.vfx.ClientMaleniaParryFeedback.render(poses, camera, partialTick);
        ElderBossesCommonConfig.IndicatorValues indicators = ElderBossesCommonConfig.VALUES.indicators();
        if (!indicators.enabled()) {
            ClientIndicatorStateStore.clear();
            return;
        }
        ClientIndicatorStateStore.setMaxActiveIndicators(
            indicators.maxActiveIndicators(),
            minecraft.level.getGameTime()
        );
        ClientIndicatorRenderer.render(
                poses,
                camera,
                minecraft.level.getGameTime(),
            partialTick,
                indicators
        );
    }
}
