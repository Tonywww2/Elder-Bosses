package com.tonywww.elder_bosses.platforms.combat;

import com.tonywww.elder_bosses.boss.promisedconsort.PromisedConsortEntity;
import com.tonywww.elder_bosses.combat.targeting.EncounterParticipation;
import com.tonywww.elder_bosses.combat.hit.ShieldBlockProbe;
import com.tonywww.elder_bosses.combat.mounted.MountedTrialEntity;
import com.tonywww.elder_bosses.platforms.arena.FissureProgress;
import com.tonywww.elder_bosses.player.PutrescenceCombat;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
//? if forge {
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.event.entity.living.ShieldBlockEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
//?} else {
/*import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
*///?}

public final class PlatformCombatEvents {
    private PlatformCombatEvents() {
    }

    public static void register() {
        //? if forge {
        MinecraftForge.EVENT_BUS.register(PlatformCombatEvents.class);
        //?} else {
        /*NeoForge.EVENT_BUS.register(PlatformCombatEvents.class);
        *///?}
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onKnightDrops(LivingDropsEvent event) {
        if (event.getEntity() instanceof MountedTrialEntity knight) knight.holdRewards(event.getDrops());
    }

    @SubscribeEvent
    public static void onHeldPlayerAttack(AttackEntityEvent event) {
        if(com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceGrab.held(event.getEntity())) event.setCanceled(true);
    }
    //? if forge {
    @SubscribeEvent
    //?}
    public static void onHeldPlayerInteract(PlayerInteractEvent event) {
        //? if forge {
        if(com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceGrab.held(event.getEntity()) && event.isCancelable()) event.setCanceled(true);
        //?} else {
        /*if(com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceGrab.held(event.getEntity())
                && event instanceof net.neoforged.bus.api.ICancellableEvent cancelable) cancelable.setCanceled(true);
        *///?}
    }

    //? if neoforge {
    /*@SubscribeEvent public static void onHeldLeftClick(PlayerInteractEvent.LeftClickBlock event) {onHeldPlayerInteract(event);}
    @SubscribeEvent public static void onHeldRightClick(PlayerInteractEvent.RightClickBlock event) {onHeldPlayerInteract(event);}
    @SubscribeEvent public static void onHeldUseItem(PlayerInteractEvent.RightClickItem event) {onHeldPlayerInteract(event);}
    @SubscribeEvent public static void onHeldUseEntity(PlayerInteractEvent.EntityInteract event) {onHeldPlayerInteract(event);}
    @SubscribeEvent public static void onHeldUseEntityPart(PlayerInteractEvent.EntityInteractSpecific event) {onHeldPlayerInteract(event);}
    *///?}

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PutrescenceCombat.clear(player);
            com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceGrab.clearCharm(player);
            notifyParticipantExit(player, EncounterParticipation.Exit.DEATH);
        }
    }

    @SubscribeEvent
    public static void onProjectileLoaded(EntityJoinLevelEvent event) {
        if(!event.getLevel().isClientSide()) com.tonywww.elder_bosses.boss.promisedconsort.ranged.PromisedConsortRangedDefense.trackReflected(event.getEntity());
        if(!event.getLevel().isClientSide() && !event.loadedFromDisk()
                && event.getEntity() instanceof net.minecraft.world.entity.projectile.Projectile projectile
                && projectile.getOwner() instanceof ServerPlayer player) {
            for(var boss:event.getLevel().getEntitiesOfClass(PromisedConsortEntity.class,player.getBoundingBox().inflate(256)))
                boss.notifySourceShoot(player);
        }
    }

    @SubscribeEvent
    public static void onProjectileImpact(ProjectileImpactEvent event) {
        if(!event.getProjectile().level().isClientSide()
                && event.getRayTraceResult() instanceof net.minecraft.world.phys.EntityHitResult maleniaHit
                && maleniaHit.getEntity() instanceof com.tonywww.elder_bosses.boss.malenia.MaleniaEntity malenia
                && malenia.deflectIncomingProjectile(event.getProjectile())) {
            event.setCanceled(true);
            return;
        }
        if(!event.getProjectile().level().isClientSide()
                && event.getRayTraceResult() instanceof net.minecraft.world.phys.EntityHitResult hit
                && hit.getEntity() instanceof PromisedConsortEntity boss && boss.reflectIncomingProjectile(event.getProjectile())) {
            event.setCanceled(true);
        }
    }

    //? if forge {
    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.player instanceof ServerPlayer player) PutrescenceCombat.tick(player);
    }

    @SubscribeEvent
    public static void onReflectedProjectileTick(TickEvent.LevelTickEvent event) {
        if(event.phase==TickEvent.Phase.END && event.level instanceof ServerLevel level) {
            FissureProgress.tick(level);
            com.tonywww.elder_bosses.boss.promisedconsort.ranged.PromisedConsortRangedDefense.expireReflected(level);
        }
    }
    //?} else {
    /*@SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) PutrescenceCombat.tick(player);
    }

    @SubscribeEvent
    public static void onReflectedProjectileTick(LevelTickEvent.Post event) {
        if(event.getLevel() instanceof ServerLevel level) {
            FissureProgress.tick(level);
            com.tonywww.elder_bosses.boss.promisedconsort.ranged.PromisedConsortRangedDefense.expireReflected(level);
        }
    }
    *///?}

    @SubscribeEvent
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PutrescenceCombat.clear(player);
            notifyParticipantExit(player, EncounterParticipation.Exit.DISCONNECT);
        }
    }

    private static void notifyParticipantExit(
            ServerPlayer player,
            EncounterParticipation.Exit reason
    ) {
        if (!(player.level() instanceof ServerLevel level)) {
            return;
        }
        for (PromisedConsortEntity boss : level.getEntitiesOfClass(
                PromisedConsortEntity.class,
                player.getBoundingBox().inflate(256.0)
        )) {
            boss.recordParticipantExit(player.getUUID(), reason);
        }
    }

    //? if forge {
    @SubscribeEvent
    public static void onShieldBlock(ShieldBlockEvent event) {
        ShieldBlockProbe.Policy policy = ShieldBlockProbe.record(
                event.getEntity(),
                event.getDamageSource(),
            event.getOriginalBlockedDamage()
        );
        if (policy == ShieldBlockProbe.Policy.OVERRIDE_BLOCK) {
            event.setBlockedDamage(0.0F);
            event.setShieldTakesDamage(false);
        } else if (policy == ShieldBlockProbe.Policy.SUPPRESS_SHIELD_DAMAGE) {
            event.setShieldTakesDamage(false);
        }
        ShieldBlockProbe.recordActual(
                event.getEntity(),
                event.getDamageSource(),
                event.getBlockedDamage()
        );
    }
    //?} else {
    /*@SubscribeEvent
    public static void onShieldBlock(LivingShieldBlockEvent event) {
        float originalBlockedDamage = event.getOriginalBlock()
            ? event.getOriginalBlockedDamage()
            : 0.0F;
        ShieldBlockProbe.Policy policy = ShieldBlockProbe.record(
            event.getEntity(),
            event.getDamageSource(),
            originalBlockedDamage
        );
        if (policy == ShieldBlockProbe.Policy.OVERRIDE_BLOCK) {
            event.setBlockedDamage(0.0F);
            event.setShieldDamage(0.0F);
        } else if (policy == ShieldBlockProbe.Policy.SUPPRESS_SHIELD_DAMAGE) {
            event.setShieldDamage(0.0F);
        }
        ShieldBlockProbe.recordActual(
            event.getEntity(),
            event.getDamageSource(),
            event.getBlockedDamage()
        );
    }
    *///?}
}
