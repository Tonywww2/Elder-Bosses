package com.tonywww.elder_bosses.platforms.combat;

import com.tonywww.elder_bosses.combat.damage.ModDamageSources;
import com.tonywww.elder_bosses.combat.damage.ModDamageTypeTags;
import com.tonywww.elder_bosses.combat.hit.PlayerAreaTargets;
import com.tonywww.elder_bosses.platforms.PlatformResourceLocation;
import com.tonywww.elder_bosses.platforms.compat.PlatformCuriosCompat;
import com.tonywww.elder_bosses.platforms.config.PlatformEquipmentConfig;
import com.tonywww.elder_bosses.platforms.registry.ModAttributes;
import com.tonywww.elder_bosses.platforms.registry.ModItems;
import com.tonywww.elder_bosses.platforms.registry.ModMobEffects;
import com.tonywww.elder_bosses.player.PutrescenceCombat;
import java.util.ArrayDeque;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import org.joml.Vector3f;
//? if forge {
import java.util.UUID;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.CriticalHitEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
//?} else {
/*import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.CriticalHitEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
*///?}

/** Only successful primary melee hits trigger procs; secondary damage cannot trigger another proc. */
public final class PlatformAccessoryEvents {
    private record Capture(DamageSource source, ServerPlayer attacker, float meleeDamage, boolean critical) {}
    private record JumpCrit(int targetId, long tick) {}
    private static final Map<ServerPlayer, JumpCrit> CRITS = new WeakHashMap<>();
    private record ExtraHit(ServerPlayer attacker, LivingEntity target, float damage, double holyRatio, boolean gravity) {}
    private static final Map<LivingEntity, Capture> CAPTURES = new WeakHashMap<>();
    private static final Map<ServerPlayer, Integer> COMBO_HITS = new WeakHashMap<>();
    private static final Map<ServerPlayer, Long> LAST_MELEE_TICK = new WeakHashMap<>();
    private static final ArrayDeque<ExtraHit> EXTRA_HITS = new ArrayDeque<>();
    private static final String GRAVITY_COOLDOWN = "ElderBossesGravityWaveReady";
    //? if forge {
    private static final UUID HELM_CAPACITY = UUID.nameUUIDFromBytes("elder_bosses:winged_helm_rot_capacity".getBytes(java.nio.charset.StandardCharsets.UTF_8));
    //?} else {
    /*private static final net.minecraft.resources.ResourceLocation HELM_CAPACITY = PlatformResourceLocation.id("winged_helm_rot_capacity");
    *///?}

    private PlatformAccessoryEvents() {}
    public static void register() {
        //? if forge {
        MinecraftForge.EVENT_BUS.register(PlatformAccessoryEvents.class);
        //?} else {
        /*NeoForge.EVENT_BUS.register(PlatformAccessoryEvents.class);
        *///?}
    }
    public static boolean helm(LivingEntity entity) {
        return entity.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.UNALLOYED_WINGED_HELM.get())
            || PlatformCuriosCompat.wearing(entity, ModItems.UNALLOYED_WINGED_HELM.get());
    }
    /** The critical event precedes hurt. Only the matching direct hit may consume this candidate. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void critical(CriticalHitEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        CRITS.remove(player);
        //? if forge {
        if (!event.isVanillaCritical() || event.getResult() == net.minecraftforge.eventbus.api.Event.Result.DENY) return;
        //?} else {
        /*if (!event.isVanillaCritical() || !event.isCriticalHit()) return;
        *///?}
        if (PlatformCuriosCompat.wearing(player, ModItems.PUTRESCENCE_CLEAVER.get())) {
            CRITS.put(player, new JumpCrit(event.getTarget().getId(), player.level().getGameTime()));
        }
    }

    private static float incoming(LivingEntity victim, DamageSource source, float amount) {
        if (victim.level().isClientSide() || !(amount > 0) || !Float.isFinite(amount)) return amount;
        var settings = PlatformEquipmentConfig.current().accessories();
        if (source.is(ModDamageSources.SCARLET_ROT) && helm(victim)) amount *= (float) (1 - settings.helmRotDamageReduction());
        if (source.is(ModDamageTypeTags.HOLY)) {
            // Each point removes 1% of the remaining holy damage.
            amount = (float) (amount * Math.pow(0.99, ModAttributes.holyResistance(victim)));
        }
        boolean secondary = source.is(ModDamageSources.CURIO_HOLY) || source.is(ModDamageSources.CURIO_GRAVITY)
                || source.is(ModDamageSources.CURIO_PUTRESCENCE);
        if (!secondary && source.getEntity() instanceof ServerPlayer attacker && attacker != victim && attacker.isAlive() && !attacker.isSpectator()) {
            var combo = ModMobEffects.combo(attacker);
            if (combo != null && PlatformCuriosCompat.wearing(attacker, ModItems.CONSECRATED_PROSTHETIC_BLADE.get()))
                amount *= (float) (1 + settings.comboBonus(combo.getAmplifier()));
            if (source.is(DamageTypes.PLAYER_ATTACK) && source.getDirectEntity() == attacker) {
                JumpCrit crit = CRITS.remove(attacker);
                boolean critical = crit != null && crit.targetId() == victim.getId()
                        && crit.tick() == attacker.level().getGameTime();
                CAPTURES.put(victim, new Capture(source, attacker, amount, critical));
            }
        }
        return amount;
    }
    private static void resolved(LivingEntity victim, DamageSource source, float amount) {
        var capture = CAPTURES.remove(victim);
        if (capture == null || capture.source() != source || !(amount > 0)) return;
        var player = capture.attacker();
        if (capture.critical()) PutrescenceCombat.startFlurry(player, victim);
        long tick = player.level().getGameTime();
        // Sweeping multiple enemies counts as one attack and rolls the gravity chance once.
        boolean firstHit = LAST_MELEE_TICK.getOrDefault(player, Long.MIN_VALUE) != tick;
        if (firstHit) LAST_MELEE_TICK.put(player, tick);
        var settings = PlatformEquipmentConfig.current().accessories();
        if (firstHit && PlatformCuriosCompat.wearing(player, ModItems.CONSECRATED_PROSTHETIC_BLADE.get())) {
            int count = COMBO_HITS.getOrDefault(player, 0) + 1;
            if (count >= settings.comboHits()) {
                var effect = ModMobEffects.combo(player);
                int amplifier = effect == null ? 0 : Math.min(3, effect.getAmplifier() + 1);
                ModMobEffects.applyCombo(player, settings.comboDurationTicks(), amplifier);
                count = 0;
            }
            COMBO_HITS.put(player, count);
        }
        double holy = PlatformCuriosCompat.wearing(player, ModItems.CIRCLET_OF_FADING_LIGHT.get()) ? settings.circletHolyDamageRatio() : 0;
        long now = player.server.overworld().getGameTime();
        boolean gravity = firstHit && PlatformCuriosCompat.wearing(player, ModItems.YOUNG_LION_GREATSWORD.get())
            && now >= player.getPersistentData().getLong(GRAVITY_COOLDOWN)
            && player.getRandom().nextFloat() < settings.gravityChance();
        if (gravity) player.getPersistentData().putLong(GRAVITY_COOLDOWN, now + settings.gravityCooldownTicks());
        if (holy > 0 || gravity) EXTRA_HITS.addLast(new ExtraHit(player, victim, capture.meleeDamage(), holy, gravity));
    }
    //? if forge {
    @SubscribeEvent(priority = EventPriority.LOW) public static void incoming(LivingHurtEvent event) {
        event.setAmount(incoming(event.getEntity(), event.getSource(), event.getAmount()));
    }
    @SubscribeEvent(priority = EventPriority.LOWEST) public static void resolved(LivingDamageEvent event) {
        if (!event.getEntity().level().isClientSide()) resolved(event.getEntity(), event.getSource(), event.getAmount());
    }
    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.player instanceof ServerPlayer player) tick(player);
    }
    //?} else {
    /*@SubscribeEvent(priority = EventPriority.LOW) public static void incoming(LivingIncomingDamageEvent event) {
        event.setAmount(incoming(event.getEntity(), event.getSource(), event.getAmount()));
    }
    @SubscribeEvent public static void resolved(LivingDamageEvent.Post event) {
        if (!event.getEntity().level().isClientSide()) resolved(event.getEntity(), event.getSource(), event.getNewDamage());
    }
    @SubscribeEvent public static void tick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) tick(player);
    }
    *///?}
    private static void tick(ServerPlayer player) {
        CRITS.remove(player);
        updateHelmCapacity(player);
        if (!player.isAlive() || !PlatformCuriosCompat.wearing(player, ModItems.CONSECRATED_PROSTHETIC_BLADE.get())) {
            COMBO_HITS.remove(player); ModMobEffects.removeCombo(player);
        }
        var iterator = EXTRA_HITS.iterator();
        var ready = new ArrayDeque<ExtraHit>();
        while (iterator.hasNext()) { var hit = iterator.next(); if (hit.attacker() == player) { ready.add(hit); iterator.remove(); } }
        for (var hit : ready) {
            if (!player.isAlive() || player.isSpectator() || hit.target().level() != player.level()) continue;
            if (hit.holyRatio() > 0 && hit.target().isAlive())
                hit.target().hurt(ModDamageSources.accessory(player.level().registryAccess(), ModDamageSources.CURIO_HOLY, player), (float) (hit.damage() * hit.holyRatio()));
            if (hit.gravity()) gravityWave(hit);
        }
    }
    private static void updateHelmCapacity(ServerPlayer player) {
        //? if forge {
        var attribute = player.getAttribute(ModAttributes.SCARLET_ROT_CAPACITY.get());
        //?} else {
        /*var attribute = player.getAttribute(ModAttributes.SCARLET_ROT_CAPACITY);
        *///?}
        if (attribute == null) return;
        double bonus = helm(player) ? PlatformEquipmentConfig.current().accessories().helmRotCapacity() : 0;
        var current = attribute.getModifier(HELM_CAPACITY);
        //? if forge {
        if (current != null && current.getAmount() == bonus) return;
        //?} else {
        /*if (current != null && current.amount() == bonus) return;
        *///?}
        attribute.removeModifier(HELM_CAPACITY);
        if (bonus == 0) return;
        //? if forge {
        attribute.addTransientModifier(new AttributeModifier(HELM_CAPACITY, "elder_bosses.winged_helm_rot_capacity", bonus, AttributeModifier.Operation.ADDITION));
        //?} else {
        /*attribute.addTransientModifier(new AttributeModifier(HELM_CAPACITY, bonus, AttributeModifier.Operation.ADD_VALUE));
        *///?}
    }
    private static void gravityWave(ExtraHit hit) {
        var player = hit.attacker(); var level = player.serverLevel();
        var settings = PlatformEquipmentConfig.current().accessories(); double radius = settings.gravityRadius();
        for (var target : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(radius),
                target -> PlayerAreaTargets.enemy(player, target, hit.target()) && target.distanceToSqr(player) <= radius * radius)) {
            if (target.hurt(ModDamageSources.accessory(level.registryAccess(), ModDamageSources.CURIO_GRAVITY, player), (float) (hit.damage() * settings.gravityDamageRatio())))
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, settings.gravitySlowTicks(), settings.gravitySlowLevel() - 1), player);
        }
        var purple = new DustParticleOptions(new Vector3f(.54F, .23F, .87F), 1.4F);
        for (int ring = 1; ring <= 3; ring++) for (int i = 0; i < 48; i++) {
            double angle = i * Math.PI / 24, r = radius * ring / 3;
            level.sendParticles(purple, player.getX() + Math.cos(angle) * r, player.getY() + .25,
                player.getZ() + Math.sin(angle) * r, 1, .03, .04, .03, 0);
        }
        level.sendParticles(ParticleTypes.PORTAL, player.getX(), player.getY() + 1, player.getZ(), 35, .7, .5, .7, .1);
        level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1, .55F);
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        var player = event.getEntity(); COMBO_HITS.remove(player); LAST_MELEE_TICK.remove(player); CRITS.remove(player);
        EXTRA_HITS.removeIf(hit -> hit.attacker() == player);
        CAPTURES.values().removeIf(capture -> capture.attacker() == player);
    }
    @SubscribeEvent public static void tooltip(ItemTooltipEvent event) {
        com.tonywww.elder_bosses.item.AccessoryTooltips.add(event.getItemStack(), event.getToolTip());
        com.tonywww.elder_bosses.item.PutrescenceTooltips.add(event.getItemStack(), event.getToolTip());
    }
}
