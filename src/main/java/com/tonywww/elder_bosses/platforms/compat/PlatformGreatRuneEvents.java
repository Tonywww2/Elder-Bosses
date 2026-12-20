package com.tonywww.elder_bosses.platforms.compat;

import com.tonywww.elder_bosses.combat.GreatRuneRally;
import com.tonywww.elder_bosses.item.GreatRune;
import com.tonywww.elder_bosses.platforms.config.PlatformEquipmentConfig;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
//? if forge {
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.AnimalTameEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
//?} else {
/*import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.AnimalTameEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
*///?}

/** Damage effects run on the server and only read the functional great-rune slot. */
public final class PlatformGreatRuneEvents {
    private static final Map<ServerPlayer, GreatRuneRally> RALLY = new WeakHashMap<>();
    private static final Map<ServerPlayer, Boolean> HEALTH_RUNE = new WeakHashMap<>();
    //? if neoforge {
    /*private static final Map<LivingEntity, Float> PRE_DAMAGE_HEALTH = new WeakHashMap<>();
    *///?}
    public static void clearInactiveRally(ServerPlayer player) {
        if (!PlatformRuneArcCurio.active(player, GreatRune.MALENIA)) RALLY.remove(player);
    }
    static void register() {
        //? if forge {
        MinecraftForge.EVENT_BUS.register(PlatformGreatRuneEvents.class);
        //?} else {
        /*NeoForge.EVENT_BUS.register(PlatformGreatRuneEvents.class);
        *///?}
    }
    //? if forge {
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void damage(LivingDamageEvent event) {
        if (event.getEntity().level().isClientSide()) return;
        float damage = adjust(event.getEntity(), event.getSource(), event.getAmount());
        event.setAmount(damage);
        resolve(event.getEntity(), event.getSource(), Math.min(damage, event.getEntity().getHealth()));
    }
    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.player instanceof ServerPlayer player) tick(player);
    }
    //?} else {
    /*@SubscribeEvent(priority = EventPriority.LOWEST)
    public static void damage(LivingDamageEvent.Pre event) {
        if (!event.getEntity().level().isClientSide()) {
            event.setNewDamage(adjust(event.getEntity(), event.getSource(), event.getNewDamage()));
            if (event.getNewDamage() > 0) PRE_DAMAGE_HEALTH.put(event.getEntity(), event.getEntity().getHealth());
            else PRE_DAMAGE_HEALTH.remove(event.getEntity());
        }
    }
    @SubscribeEvent public static void damageResolved(LivingDamageEvent.Post event) {
        if (!event.getEntity().level().isClientSide()) {
            Float before = PRE_DAMAGE_HEALTH.remove(event.getEntity());
            float actual = before == null ? event.getNewDamage() : Math.min(event.getNewDamage(), Math.max(0, before - event.getEntity().getHealth()));
            resolve(event.getEntity(), event.getSource(), actual);
        }
    }
    @SubscribeEvent public static void tick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) tick(player);
    }
    *///?}
    private static float adjust(LivingEntity victim, DamageSource source, float amount) {
        if (!(amount > 0) || !Float.isFinite(amount)) return amount;
        if (source.getEntity() instanceof ServerPlayer attacker && attacker != victim && attacker.isAlive() && !attacker.isSpectator()) {
            var settings = PlatformEquipmentConfig.current().greatRunes();
            if (PlatformRuneArcCurio.active(attacker, GreatRune.RADAHN)) amount *= (float) (1 + settings.radahnDamageBonus());
            if (amount >= victim.getHealth() && PlatformRuneArcCurio.active(attacker, GreatRune.MIQUELLA) && tame(victim, attacker)) {
                float retained = (float) Math.min(victim.getMaxHealth(), settings.tameHealth());
                if (victim.getHealth() < retained) victim.setHealth(retained);
                amount = Math.max(0, victim.getHealth() - retained);
            }
        }
        return amount;
    }
    private static void resolve(LivingEntity victim, DamageSource source, float damage) {
        if (!(damage > 0) || !Float.isFinite(damage)) return;
        long tick = victim.level().getGameTime();
        var settings = PlatformEquipmentConfig.current().greatRunes();
        if (victim instanceof ServerPlayer player && PlatformRuneArcCurio.active(player, GreatRune.MALENIA))
            RALLY.computeIfAbsent(player, ignored -> new GreatRuneRally()).record(tick, settings.rallyWindowTicks(), damage);
        if (source.getEntity() instanceof ServerPlayer attacker && attacker != victim && attacker.isAlive()
                && !attacker.isSpectator() && PlatformRuneArcCurio.active(attacker, GreatRune.MALENIA)) {
            var memory = RALLY.get(attacker);
            if (memory == null) return;
            // Pause after each conversion; at most flat + max-health share per rolling second.
            double heal = Math.min(memory.convertible(tick, settings.rallyPerSecondLimit(attacker.getMaxHealth())),
                    damage * settings.rallyRatio());
            heal = Math.min(heal, attacker.getMaxHealth() - attacker.getHealth());
            if (heal <= 0) return;
            float before = attacker.getHealth();
            attacker.heal((float) heal);
            memory.consume(tick, Math.max(0, attacker.getHealth() - before), settings.rallyIntervalTicks());
        }
    }
    private static boolean tame(LivingEntity victim, ServerPlayer player) {
        if (!PlatformEquipmentConfig.current().greatRunes().tamingEnabled() || !(victim instanceof Animal animal)) return false;
        if (!(victim instanceof TamableAnimal) && !(victim instanceof AbstractHorse)) return false;
        var event = new AnimalTameEvent(animal, player);
        //? if forge {
        if (MinecraftForge.EVENT_BUS.post(event)) return false;
        //?} else {
        /*if (NeoForge.EVENT_BUS.post(event).isCanceled()) return false;
        *///?}
        if (victim instanceof TamableAnimal tameable) {
            tameable.tame(player); tameable.setOrderedToSit(false);
        } else if (victim instanceof AbstractHorse horse) {
            horse.setOwnerUUID(player.getUUID()); horse.setTamed(true);
        }
        if (victim instanceof net.minecraft.world.entity.Mob mob) mob.setTarget(null);
        victim.setLastHurtByMob(null);
        player.serverLevel().sendParticles(ParticleTypes.HEART, victim.getX(), victim.getY() + victim.getBbHeight() * .7,
                victim.getZ(), 8, .3, .3, .3, .02);
        return true;
    }
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void death(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) { RALLY.remove(player); HEALTH_RUNE.remove(player); }
        if (event.getSource().getEntity() instanceof ServerPlayer player && player != event.getEntity()
                && player.isAlive() && !player.isSpectator() && PlatformRuneArcCurio.active(player, GreatRune.MIQUELLA)
                && tame(event.getEntity(), player)) {
            event.setCanceled(true);
            event.getEntity().setHealth((float) Math.min(event.getEntity().getMaxHealth(), PlatformEquipmentConfig.current().greatRunes().tameHealth()));
        }
    }
    private static void tick(ServerPlayer player) {
        boolean health = PlatformRuneArcCurio.active(player, GreatRune.RADAHN);
        if (Boolean.TRUE.equals(HEALTH_RUNE.put(player, health)) && !health && player.getHealth() > player.getMaxHealth()) player.setHealth(player.getMaxHealth());
        if (!player.isAlive() || player.isSpectator() || !PlatformRuneArcCurio.active(player, GreatRune.MALENIA)) RALLY.remove(player);
        else { var memory = RALLY.get(player); if (memory != null) memory.available(player.level().getGameTime()); }
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        RALLY.remove(event.getEntity()); HEALTH_RUNE.remove(event.getEntity());
    }
}
