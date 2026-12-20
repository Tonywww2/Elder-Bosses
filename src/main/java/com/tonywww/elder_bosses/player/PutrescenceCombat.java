package com.tonywww.elder_bosses.player;

import com.tonywww.elder_bosses.combat.damage.ModDamageSources;
import com.tonywww.elder_bosses.combat.hit.PlayerAreaTargets;
import com.tonywww.elder_bosses.combat.mounted.MountedSound;
import com.tonywww.elder_bosses.combat.mounted.TrialSurface;
import com.tonywww.elder_bosses.network.PutrescenceEffectPacket;
import com.tonywww.elder_bosses.network.PutrescenceEffectPacket.Kind;
import com.tonywww.elder_bosses.platforms.compat.PlatformCuriosCompat;
import com.tonywww.elder_bosses.platforms.config.PlatformEquipmentConfig;
import com.tonywww.elder_bosses.platforms.network.PlatformNetwork;
import com.tonywww.elder_bosses.platforms.registry.ModItems;
import com.tonywww.elder_bosses.platforms.registry.ModSoundEvents;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Server authority for both remembrance skills. Waves do not retain a player, world or victim. */
public final class PutrescenceCombat {
    public static final int CHOPS = 3;
    private static final Map<ServerPlayer, Flurry> FLURRIES = new WeakHashMap<>();
    private record Flurry(ResourceKey<Level> dimension, int primary, float damage, long next, int index) {}
    private static final Map<ServerPlayer, Wave> WAVES = new WeakHashMap<>();
    private record Wave(ResourceKey<Level> dimension, long start, Vec3 origin, Set<UUID> contacts) {}

    private PutrescenceCombat() {}

    /** Capture attack power before the player can switch weapons. The critical multiplier applies only to the opener. */
    public static void startFlurry(ServerPlayer caster, LivingEntity victim) {
        var item = ModItems.PUTRESCENCE_CLEAVER.get();
        if (FLURRIES.containsKey(caster) || caster.getCooldowns().isOnCooldown(item)
                || !PlatformCuriosCompat.wearing(caster, item)) return;
        var settings = PlatformEquipmentConfig.current().putrescence();
        float damage = (float) (caster.getAttributeValue(Attributes.ATTACK_DAMAGE) * settings.chopDamageRatio());
        if (!(damage > 0) || !Float.isFinite(damage)) return;
        FLURRIES.put(caster, new Flurry(caster.level().dimension(), victim.getId(), damage,
                caster.level().getGameTime() + 1, 0));
    }

    private static void tickFlurry(ServerPlayer caster, Flurry chain) {
        var level = caster.serverLevel();
        var item = ModItems.PUTRESCENCE_CLEAVER.get();
        var settings = PlatformEquipmentConfig.current().putrescence();
        if (!caster.isAlive() || caster.isSpectator() || chain.dimension() != level.dimension()
                || !PlatformCuriosCompat.wearing(caster, item)) {
            FLURRIES.remove(caster);
            if (chain.index() > 0) caster.getCooldowns().addCooldown(item, settings.cleaverCooldownTicks());
            return;
        }
        long now = level.getGameTime();
        if (now < chain.next()) return;
        strike(caster, chain, (float) settings.chopRadius());
        // A damage callback can remove the player while a slash is being resolved.
        if (FLURRIES.get(caster) != chain) return;
        if (chain.index() + 1 == CHOPS) {
            FLURRIES.remove(caster);
            caster.getCooldowns().addCooldown(item, settings.cleaverCooldownTicks());
        } else {
            FLURRIES.put(caster, new Flurry(chain.dimension(), chain.primary(), chain.damage(),
                    now + settings.chopIntervalTicks(), chain.index() + 1));
        }
    }

    private static void strike(ServerPlayer caster, Flurry chain, float radius) {
        var level = caster.serverLevel();
        Vec3 origin = caster.position();
        Vec3 forward = Vec3.directionFromRotation(0, caster.getYRot());
        Kind kind = switch (chain.index()) {
            case 0 -> Kind.SLASH_LEFT;
            case 1 -> Kind.SLASH_RIGHT;
            default -> Kind.CHOP;
        };
        cue(caster, origin, kind, radius, kind == Kind.CHOP ? MountedSound.CLEAVE : MountedSound.SWING,
                kind == Kind.CHOP ? .96F : 1.12F + chain.index() * .15F);
        var bounds = new AABB(origin.x - radius, origin.y - .65, origin.z - radius,
                origin.x + radius, origin.y + 2.85, origin.z + radius);
        var source = ModDamageSources.accessory(level.registryAccess(), ModDamageSources.CURIO_PUTRESCENCE, caster);
        for (var target : level.getEntitiesOfClass(LivingEntity.class, bounds,
                e -> PlayerAreaTargets.enemy(caster, e, e.getId() == chain.primary() ? e : null))) {
            if (!caster.isAlive() || caster.level() != level) return;
            Vec3 offset = target.position().subtract(origin);
            double width = target.getBbWidth() * .5;
            if (offset.horizontalDistance() > radius + width) continue;
            double axial = forward.dot(offset);
            double lateral = Math.abs(forward.x * offset.z - forward.z * offset.x);
            if (axial < -width || lateral > axial + width * Math.sqrt(2)) continue;
            if (caster.hasLineOfSight(target)) target.hurt(source, chain.damage());
        }
    }

    public static void cast(ServerPlayer caster) {
        var settings = PlatformEquipmentConfig.current().putrescence();
        var level = caster.serverLevel();
        Vec3 origin = caster.position();
        double ground = TrialSurface.height(level, origin.x, origin.z, origin.y);
        if (Double.isFinite(ground) && ground <= origin.y + .1) origin = new Vec3(origin.x, ground, origin.z);
        cue(caster, origin, Kind.VORTEX, (float) settings.vortexRadius(), MountedSound.WAVE, 1.23F);
        if (settings.vortexDamage() > 0) {
            WAVES.put(caster, new Wave(level.dimension(), level.getGameTime(), origin, new HashSet<>()));
        }
    }

    public static void clear(ServerPlayer caster) {
        FLURRIES.remove(caster);
        WAVES.remove(caster);
    }

    public static void tick(ServerPlayer caster) {
        Flurry chain = FLURRIES.get(caster);
        if (chain != null) tickFlurry(caster, chain);
        Wave wave = WAVES.get(caster);
        if (wave == null) return;
        var level = caster.serverLevel();
        long age = level.getGameTime() - wave.start();
        if (!caster.isAlive() || caster.isSpectator() || level.dimension() != wave.dimension()
                || age < 0 || age > PutrescenceEffectPacket.WAVE_TICKS
                || !level.hasChunkAt(BlockPos.containing(wave.origin()))) {
            WAVES.remove(caster);
            return;
        }
        if (age == 0) return;
        if (age == PutrescenceEffectPacket.WAVE_TICKS) WAVES.remove(caster);
        var settings = PlatformEquipmentConfig.current().putrescence();
        double speed = settings.vortexRadius() / PutrescenceEffectPacket.WAVE_TICKS;
        double front = age * speed;
        Vec3 origin = wave.origin();
        var bounds = new AABB(origin, origin).inflate(front, 3.25, front);
        for (var target : level.getEntitiesOfClass(LivingEntity.class, bounds,
                e -> !wave.contacts().contains(e.getUUID()) && PlayerAreaTargets.enemy(caster, e, null))) {
            if (!caster.isAlive() || caster.level() != level) return;
            double distance = target.position().subtract(origin).horizontalDistance();
            double half = target.getBbWidth() * .5;
            if (distance - half > front || distance + half < front - speed) continue;
            double floor = TrialSurface.height(level, target.getX(), target.getZ(), origin.y);
            if (!Double.isFinite(floor) || target.getY() > floor + 1.15 || target.getY() < floor - .65) continue;
            // Use the original cast even when the caster subsequently moves behind cover.
            var sight = new ClipContext(origin.add(0, .85, 0),
                    target.position().add(0, Math.min(.85, target.getBbHeight() * .7), 0),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster);
            if (level.clip(sight).getType() != HitResult.Type.MISS) continue;
            wave.contacts().add(target.getUUID());
            if (target.hurt(caster.damageSources().indirectMagic(caster, caster), (float) settings.vortexDamage())
                    && target.isAlive() && target.level() == level && settings.vortexSlowTicks() > 0) {
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, settings.vortexSlowTicks(), 1), caster);
            }
        }
    }

    private static void cue(ServerPlayer caster, Vec3 origin, Kind kind, float radius, MountedSound sound, float pitch) {
        var packet = new PutrescenceEffectPacket(kind, caster.getId(), origin, caster.getYRot(), radius);
        var level = caster.serverLevel();
        double range = 32 + radius;
        for (ServerPlayer viewer : level.players()) {
            if (viewer.position().distanceToSqr(origin) <= range * range) PlatformNetwork.sendTo(viewer, packet);
        }
        level.playSound(null, origin.x, origin.y, origin.z, ModSoundEvents.mountedAction(sound),
                SoundSource.PLAYERS, .72F, pitch);
    }
}
