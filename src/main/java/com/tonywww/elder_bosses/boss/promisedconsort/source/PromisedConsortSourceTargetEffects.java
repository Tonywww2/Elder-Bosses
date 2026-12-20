package com.tonywww.elder_bosses.boss.promisedconsort.source;

import com.tonywww.elder_bosses.boss.promisedconsort.PromisedConsortEntity;
import com.tonywww.elder_bosses.combat.status.BuildupDecay;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;

import static com.tonywww.elder_bosses.boss.promisedconsort.source.PromisedConsortSourceTimeline.GAME_TICK_MICROS;

/** Bloodflame (10690 -> 10691) pulses build bleed independently of natural decay. */
public final class PromisedConsortSourceTargetEffects {
    private final PromisedConsortEntity owner;
    private final PromisedConsortSourceCombat combat;
    private final Map<UUID, Bleed> meters = new HashMap<>();

    private static final class Bleed {
        final BuildupDecay decay = new BuildupDecay(GAME_TICK_MICROS);
        double amount;
        long end, next;
    }

    public record Meter(UUID target, double amount, long end, long next, long nextDecay) {}
    public record SavedState(List<Meter> meters) {}

    public PromisedConsortSourceTargetEffects(PromisedConsortSourceCombat combat, PromisedConsortEntity owner) {
        this.combat = combat;
        this.owner = owner;
    }

    public void apply(LivingEntity target, int id, long now) {
        if (id != 10690) return;
        var config = owner.sourceConfig();
        Bleed meter = meters.computeIfAbsent(target.getUUID(), uuid -> new Bleed());
        meter.end = now + Math.round(config.number("bleed.duration_ticks") * GAME_TICK_MICROS);
        meter.next = now + Math.round(config.number("bleed.pulse_interval_ticks") * GAME_TICK_MICROS);
    }

    public void tick(long now) {
        if (meters.isEmpty()) return;
        var config = owner.sourceConfig();
        long interval = Math.round(config.number("bleed.pulse_interval_ticks") * GAME_TICK_MICROS);
        double gain = config.number("bleed.buildup_per_pulse");
        double threshold = config.number("bleed.threshold");
        int delay = (int) config.number("bleed.decay_delay_ticks");
        int decayInterval = (int) config.number("bleed.decay_interval_ticks");
        double loss = config.number("bleed.decay_per_interval");
        for (var entry : List.copyOf(meters.entrySet())) {
            var target = owner.level() instanceof ServerLevel server ? server.getEntity(entry.getKey()) : null;
            if (!(target instanceof LivingEntity living) || !living.isAlive()) {
                meters.remove(entry.getKey());
                continue;
            }
            Bleed meter = entry.getValue();
            // Process missed pulses at their actual timestamps, including any decay due before each gain.
            while (meter.next <= now && meter.next <= meter.end) {
                long at = meter.next;
                meter.next += interval;
                if (gain <= 0) continue;
                meter.amount = meter.decay.advance(meter.amount, at, decayInterval, loss) + gain;
                meter.decay.refresh(at, delay);
                if (meter.amount >= threshold) {
                    meter.amount -= threshold;
                    if (meter.amount == 0) meter.decay.clear();
                    float damage = (float) (living.getMaxHealth() * config.number("bleed.health_ratio") + config.number("bleed.flat"));
                    living.hurt(owner.level().damageSources().mobAttack(owner), damage);
                    combat.visuals().pulse(4080, living.getBoundingBox().getCenter(), living.getLookAngle(), now);
                }
            }
            meter.amount = meter.decay.advance(meter.amount, now, decayInterval, loss);
            if (meter.amount == 0 && now > meter.end) meters.remove(entry.getKey());
        }
    }

    public SavedState save() {
        return new SavedState(meters.entrySet().stream().map(e -> {
            Bleed meter = e.getValue();
            return new Meter(e.getKey(), meter.amount, meter.end, meter.next, meter.decay.next());
        }).toList());
    }

    public void restore(SavedState saved, long shift) {
        meters.clear();
        for (var s : saved.meters()) {
            var meter = new Bleed();
            meter.amount = s.amount();
            meter.end = Math.addExact(s.end(), shift);
            meter.next = Math.addExact(s.next(), shift);
            if (s.nextDecay() != BuildupDecay.UNSET) meter.decay.restore(Math.addExact(s.nextDecay(), shift));
            meters.put(s.target(), meter);
        }
    }

    public void clear() { meters.clear(); }
}
