package com.tonywww.elder_bosses.platforms.client;

import com.tonywww.elder_bosses.ElderBosses;
import com.tonywww.elder_bosses.client.state.ClientBossStateStore;
import com.tonywww.elder_bosses.client.state.ClientIndicatorStateStore;
import com.tonywww.elder_bosses.client.state.ClientRotStateStore;
import com.tonywww.elder_bosses.client.vfx.ClientArenaExitWarning;
import com.tonywww.elder_bosses.client.vfx.ClientBossVfxController;
import com.tonywww.elder_bosses.client.audio.ClientBossMusic;
import com.tonywww.elder_bosses.client.hud.ClientBossVictoryBanner;
import com.tonywww.elder_bosses.client.hud.ElderBossesHudRenderer;
import com.tonywww.elder_bosses.client.ClientMountedTrials;
import com.tonywww.elder_bosses.client.PutrescenceEffects;
import com.tonywww.elder_bosses.combat.mounted.MountedTrialEntity;
//? if forge {
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.CustomizeGuiOverlayEvent;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.fml.common.Mod;
//?} else {
/*import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.CustomizeGuiOverlayEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
*///?}

//? if forge {
@Mod.EventBusSubscriber(modid = ElderBosses.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
//?} else {
/*@EventBusSubscriber(modid = ElderBosses.MOD_ID, bus = EventBusSubscriber.Bus.GAME, value = Dist.CLIENT)
*///?}
public final class ClientGameEvents {
    private ClientGameEvents() {
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBossBar(CustomizeGuiOverlayEvent.BossEventProgress event) {
        var knight = ClientMountedTrials.healthBarOwner(event.getBossEvent().getId());
        if (knight != null) {
            ElderBossesHudRenderer.renderKnightStagger(event.getGuiGraphics(), event.getX(), event.getY(),
                    event.getIncrement(), knight.strain(), knight.staggerProtected());
        }
    }

    @SubscribeEvent
    //? if forge {
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            ClientMountedTrials.tick();
            PutrescenceEffects.tick();
            ClientBossMusic.tick();
            ClientArenaExitWarning.tick();
            com.tonywww.elder_bosses.client.vfx.ClientConsortArenaOutline.tick();
            ClientBossVictoryBanner.tick();
            com.tonywww.elder_bosses.client.render.ConsortGrabPlayerRenderer.lockLocalInput();
        com.tonywww.elder_bosses.client.vfx.ClientMaleniaSkillEffects.tick();
        com.tonywww.elder_bosses.client.vfx.ClientConsortSourceEffects.tick();
        }
    }
    //?} else {
    /*public static void onClientTick(ClientTickEvent.Post event) {
        ClientMountedTrials.tick();
        PutrescenceEffects.tick();
        ClientBossMusic.tick();
        ClientArenaExitWarning.tick();
        com.tonywww.elder_bosses.client.vfx.ClientConsortArenaOutline.tick();
        ClientBossVictoryBanner.tick();
        com.tonywww.elder_bosses.client.render.ConsortGrabPlayerRenderer.lockLocalInput();
        com.tonywww.elder_bosses.client.vfx.ClientMaleniaSkillEffects.tick();
        com.tonywww.elder_bosses.client.vfx.ClientConsortSourceEffects.tick();
    }
    *///?}

    @SubscribeEvent
    public static void onGrabPlayerRender(RenderPlayerEvent.Pre event) {
        com.tonywww.elder_bosses.client.render.ConsortGrabPlayerRenderer.prepare(event.getEntity(),event.getPartialTick(),event.getPoseStack());
    }

    @SubscribeEvent
    public static void onGrabHands(RenderHandEvent event) {
        var player=net.minecraft.client.Minecraft.getInstance().player;
        if(player!=null && com.tonywww.elder_bosses.client.render.ConsortGrabPlayerRenderer.owner(player)!=null) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onGrabInput(InputEvent.InteractionKeyMappingTriggered event) {
        var player=net.minecraft.client.Minecraft.getInstance().player;
        if(player!=null && com.tonywww.elder_bosses.client.render.ConsortGrabPlayerRenderer.owner(player)!=null) {
            event.setCanceled(true);event.setSwingHand(false);
        }
    }

    @SubscribeEvent
    public static void onPlaySound(PlaySoundEvent event) {
        event.setSound(ClientBossMusic.filterBackgroundMusic(event.getSound(),event.getOriginalSound(),
                net.minecraft.client.Minecraft.getInstance().getSoundManager()));
    }

    @SubscribeEvent
    public static void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()) {
            if (event.getEntity() instanceof MountedTrialEntity trial) ClientMountedTrials.track(trial);
            com.tonywww.elder_bosses.client.vfx.ClientBossRenderIndex.onEntityChanged(event.getEntity());
        }
    }

    @SubscribeEvent
    public static void onEntityLeaveLevel(EntityLeaveLevelEvent event) {
        if (!event.getLevel().isClientSide()) {
            return;
        }

        if (event.getEntity() instanceof MountedTrialEntity trial) ClientMountedTrials.untrack(trial);
        com.tonywww.elder_bosses.client.vfx.ClientShaderWorldPass.clear();
        com.tonywww.elder_bosses.client.vfx.ClientBossRenderIndex.onEntityChanged(event.getEntity());
        int entityId = event.getEntity().getId();
        if (event.getEntity() instanceof com.tonywww.elder_bosses.boss.promisedconsort.PromisedConsortEntity) {
            com.tonywww.elder_bosses.client.vfx.ClientConsortEnergyRenderer.remove(entityId);
            com.tonywww.elder_bosses.client.vfx.ClientConsortHolyColumns.remove(entityId);
            com.tonywww.elder_bosses.client.vfx.ClientConsortGreatLight.remove(entityId);
            com.tonywww.elder_bosses.client.vfx.ClientConsortBladeTrails.remove(entityId);
        }
        ClientBossMusic.onTrackingEnd(entityId);
        ClientBossStateStore.onTrackingEnd(entityId);
        ClientIndicatorStateStore.onTrackingEnd(entityId);
        ClientRotStateStore.onTrackingEnd(entityId);
        ClientBossVfxController.onTrackingEnd(entityId);
        com.tonywww.elder_bosses.client.vfx.ClientMaleniaSkillEffects.remove(entityId);
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (!event.getLevel().isClientSide()) {
            return;
        }

        clearConsortTransientEffects();
        ClientBossStateStore.onDimensionChanged();
        ClientBossVictoryBanner.clear();
        ClientBossMusic.clear();
        ClientIndicatorStateStore.onDimensionChanged();
        ClientRotStateStore.onDimensionChanged();
        ClientMountedTrials.clear();
        PutrescenceEffects.clear();
        ClientBossVfxController.clear();
        com.tonywww.elder_bosses.client.vfx.ClientMaleniaSkillEffects.clear();
        com.tonywww.elder_bosses.client.vfx.ClientConsortGravityDistortion.clear();
        com.tonywww.elder_bosses.client.vfx.ClientConsortArenaOutline.clear();
        com.tonywww.elder_bosses.client.vfx.ClientConsortGreatLight.clear();
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        clearConsortTransientEffects();
        com.tonywww.elder_bosses.client.vfx.ClientShaderWorldPass.clear();
        com.tonywww.elder_bosses.client.vfx.ClientConsortArenaOutline.clear();
        com.tonywww.elder_bosses.client.vfx.ClientConsortGreatLight.clear();
        com.tonywww.elder_bosses.platforms.config.PlatformEquipmentConfig.disconnect();
        ClientBossStateStore.onDisconnect();
        ClientBossVictoryBanner.clear();
        ClientBossMusic.clear();
        ClientIndicatorStateStore.onDisconnect();
        ClientRotStateStore.onDisconnect();
        ClientMountedTrials.clear();
        PutrescenceEffects.clear();
        ClientBossVfxController.clear();
        com.tonywww.elder_bosses.client.vfx.ClientMaleniaSkillEffects.clear();
        com.tonywww.elder_bosses.client.vfx.ClientConsortGravityDistortion.clear();
    }

    private static void clearConsortTransientEffects() {
        ClientArenaExitWarning.clear();
        com.tonywww.elder_bosses.client.vfx.ClientBossRenderIndex.clear();
        com.tonywww.elder_bosses.client.indicator.ClientIndicatorRenderer.clear();
        com.tonywww.elder_bosses.client.vfx.ClientConsortBladeTrails.clear();
        PlatformAnimationQueryCleanup.clear();
        com.tonywww.elder_bosses.client.render.CompactModelPoses.clear();
        com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceFfx.clearCache();
        com.tonywww.elder_bosses.client.vfx.ClientConsortHolyColumns.clear();
        com.tonywww.elder_bosses.client.vfx.ClientConsortEnergyRenderer.clear();
    }
}
