package com.tonywww.elder_bosses.combat.mounted;

import com.tonywww.elder_bosses.combat.mounted.MountedPattern.Move;
import com.tonywww.elder_bosses.combat.status.BuildupDecay;
import com.tonywww.elder_bosses.platforms.config.MountedTrialSettings;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;

/** A short-lived ledger per caster. Never attach buildup to a player's saved data. */
final class TrialFrost {
    private final Map<UUID, Meter> victims = new HashMap<>();
    private boolean dirty;
    private int threshold;

    static final class Meter {
        private final int entityId;
        private final boolean player;
        private long seen;
        private long immuneUntil;
        private final BuildupDecay decay = new BuildupDecay();
        private int value;

        Meter(int entityId, boolean player) {
            this.entityId = entityId;
            this.player = player;
        }

        int value() { return value; }

        boolean add(int amount, long now, MountedTrialSettings config) {
            if (now < immuneUntil || amount <= 0) return false;
            decay(now, config);
            value += amount;
            if (value < config.frostThreshold()) {
                decay.refresh(now, config.frostDecayDelayTicks());
                return false;
            }
            value = 0;
            decay.clear();
            immuneUntil = now + config.frostImmunityTicks();
            return true;
        }

        void decay(long now, MountedTrialSettings config) {
            value = (int) decay.advance(value, now, config.frostDecayIntervalTicks(), config.frostDecayPerInterval());
        }
    }

    void hit(MountedTrialEntity caster, LivingEntity target, Move move, MountedTrialSettings config) {
        if (!config.frostEnabled() || !(caster.level() instanceof ServerLevel level)) return;
        int amount = switch (move) {
            case PULSE -> config.pulseFrost();
            case UNDERTOW -> config.undertowFrost();
            case FAN -> config.fanFrost();
            default -> 0;
        };
        if (amount == 0) return;
        Meter meter = victims.computeIfAbsent(target.getUUID(),
                id -> new Meter(target.getId(), target instanceof ServerPlayer));
        int before = meter.value();
        boolean triggered = meter.add(amount, level.getGameTime(), config);
        if (meter.player && before != meter.value()) dirty = true;
        if (!triggered) return;
        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, config.frostSlowTicks(), 0), caster);
        level.sendParticles(ParticleTypes.SNOWFLAKE, target.getX(), target.getY(0.5), target.getZ(),
                22, 0.45, 0.6, 0.45, 0.055);
        MountedSound.FROST.play(level, target.position(), 1.0F);
    }

    void tick(Iterable<? extends LivingEntity> roster, long now, MountedTrialSettings config) {
        if (victims.isEmpty()) return;
        if (!config.frostEnabled()) {
            clear();
            return;
        }
        // Reuse the combat roster. Do not scan the world or keep references to disconnected players.
        for (LivingEntity target : roster) {
            Meter meter = victims.get(target.getUUID());
            if (meter != null && meter.entityId == target.getId() && target.isAlive()) meter.seen = now;
        }
        var iterator = victims.values().iterator();
        while (iterator.hasNext()) {
            Meter meter = iterator.next();
            int before = meter.value();
            meter.decay(now, config);
            boolean remove = meter.seen != now || (meter.value() == 0 && now >= meter.immuneUntil);
            if (meter.player && (remove || before != meter.value())) dirty = true;
            if (remove) iterator.remove();
        }
    }

    void clear() {
        if (!victims.isEmpty()) dirty = true;
        victims.clear();
    }

    /** Only send HUD changes. Creatures and private UUIDs are never included. */
    CompoundTag changes(int nextThreshold) {
        if (!dirty && (threshold == nextThreshold || victims.isEmpty())) return null;
        threshold = nextThreshold;
        dirty = false;
        CompoundTag result = new CompoundTag();
        for (Meter meter : victims.values()) {
            if (meter.player && meter.value() > 0) {
                result.putFloat(Integer.toString(meter.entityId), Math.min(1F, (float) meter.value() / threshold));
            }
        }
        return result;
    }
}
