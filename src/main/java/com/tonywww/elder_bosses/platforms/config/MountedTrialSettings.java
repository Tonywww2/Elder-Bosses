package com.tonywww.elder_bosses.platforms.config;

import com.tonywww.elder_bosses.combat.damage.DamageFormula;
import com.tonywww.elder_bosses.combat.damage.ModDamageTypeTags;
import com.tonywww.elder_bosses.combat.mounted.MountedDamage;
import com.tonywww.elder_bosses.combat.mounted.MountedPattern;
import com.tonywww.elder_bosses.combat.mounted.MountedPattern.Move;
import com.tonywww.elder_bosses.combat.mounted.MountedRanges;
import com.tonywww.elder_bosses.combat.mounted.MountedResistance;
import com.tonywww.elder_bosses.combat.status.BuildupDecay;
import com.tonywww.elder_bosses.combat.targeting.CreatureCombatMode;
import com.tonywww.elder_bosses.network.NetworkLimits;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.world.damagesource.DamageSource;

/** Immutable server settings shared by the fissure encounter and mounted trials. */
public record MountedTrialSettings(
        CreatureCombatMode creatureCombatMode,
        double creatureTargetWeight,
        int disengageGraceTicks,
        boolean unloadResetsFight,
        double staggerCapacityRatio,
        int staggerDurationTicks,
        int staggerImmunityTicks,
        int staggerRapidWindowTicks,
        double staggerRapidFraction,
        double phaseHealthRatio,
        double damageMultiplier,
        double magicChance,
        int splitCooldownTicks,
        int pulseCooldownTicks,
        int relayCooldownTicks,
        int undertowCooldownTicks,
        int fanCooldownTicks,
        int sweepCooldownTicks,
        int glideCooldownTicks,
        int spitCooldownTicks,
        int slamCooldownTicks,
        int counterCooldownTicks,
        int hookCooldownTicks,
        int breakoutCooldownTicks,
        int whirlCooldownTicks,
        int orbitCooldownTicks,
        int rushThrowCooldownTicks,
        int stompCooldownTicks,
        boolean frostEnabled,
        int frostThreshold,
        int pulseFrost,
        int undertowFrost,
        int fanFrost,
        int frostDecayDelayTicks,
        int frostDecayIntervalTicks,
        int frostDecayPerInterval,
        int frostSlowTicks,
        int frostImmunityTicks,
        MountedRanges hitboxes,
        Map<MountedDamage, DamageFormula> damageFormulas,
        double healthPerExtraPlayer,
        int maxScaledPlayers,
        Map<MountedResistance, Double> resistances
) {
    public static final MountedTrialSettings DEFAULTS = new MountedTrialSettings(
            CreatureCombatMode.DISABLED, 0.1, 60, true, 0.20, 50, 80, 40, 0.25, 0.65, 1.0, 0.30, 300, 480, 180, 260, 145,
            70, 105, 105, 130, 74, 76, 145, 170, 35, 220, 100,
            true, 100, 34, 40, 22, BuildupDecay.DEFAULT_DELAY_TICKS, BuildupDecay.DEFAULT_INTERVAL_TICKS,
            BuildupDecay.DEFAULT_AMOUNT, 60, 100, MountedRanges.DEFAULTS, formulas(MountedDamage::defaults),
            0.45, 4, multipliers(MountedResistance::defaultMultiplier));

    public MountedTrialSettings {
        damageFormulas = Map.copyOf(damageFormulas);
        if (damageFormulas.size() != MountedDamage.values().length) {
            throw new IllegalArgumentException("Missing mounted attack damage formula");
        }
        resistances = Map.copyOf(resistances);
        if (resistances.size() != MountedResistance.values().length) {
            throw new IllegalArgumentException("Missing mounted resistance");
        }
    }

    public DamageFormula damage(MountedDamage key) {
        return damageFormulas.get(key);
    }

    /** Incoming multiplier for this hit. Commands and the void keep their full damage. */
    public double resistance(DamageSource source) {
        return source.is(ModDamageTypeTags.BYPASSES_BOSS_SCALING) ? 1 : resistances.get(MountedResistance.of(source));
    }

    private static Map<MountedDamage, DamageFormula> formulas(Function<MountedDamage, DamageFormula> read) {
        var values = new EnumMap<MountedDamage, DamageFormula>(MountedDamage.class);
        for (var key : MountedDamage.values()) values.put(key, read.apply(key));
        return values;
    }

    private static Map<MountedResistance, Double> multipliers(Function<MountedResistance, Double> read) {
        var values = new EnumMap<MountedResistance, Double>(MountedResistance.class);
        for (var key : MountedResistance.values()) values.put(key, read.apply(key));
        return values;
    }

    private static Supplier<Integer> cooldown(LocalizedConfigBuilder builder, Move opener, int ticks) {
        return builder.defineInRange(opener.name().toLowerCase(Locale.ROOT) + "_cooldown_ticks",
                ticks, MountedPattern.duration(opener), NetworkLimits.MAX_TICKS);
    }

    static Supplier<MountedTrialSettings> register(LocalizedConfigBuilder builder) {
        builder.push("mounted_trial");
        MountedBaseAttributes.register(builder);
        builder.push("multiplayer");
        var extraHealth = builder.defineInRange("health_per_extra_player", DEFAULTS.healthPerExtraPlayer(), 0.0, 10.0);
        var scaledPlayers = builder.defineInRange("max_scaled_players", DEFAULTS.maxScaledPlayers(), 1, 16);
        builder.pop();
        builder.push("resistance");
        var resistances = new EnumMap<MountedResistance, Supplier<Double>>(MountedResistance.class);
        for (var key : MountedResistance.values()) {
            resistances.put(key, builder.defineInRange(key.key(), key.defaultMultiplier(), 0.0, 100.0));
        }
        builder.pop();
        var mode = builder.define("creature_combat_mode", "disabled", CreatureCombatMode::valid);
        var weight = builder.defineInRange("creature_target_weight", DEFAULTS.creatureTargetWeight(), 0.0, 1.0);
        var grace = builder.defineInRange("disengage_grace_ticks", DEFAULTS.disengageGraceTicks(), 0, NetworkLimits.MAX_TICKS);
        var unloadReset = builder.define("unload_resets_fight", DEFAULTS.unloadResetsFight());
        var capacity = builder.defineInRange("stagger_capacity_health_ratio", DEFAULTS.staggerCapacityRatio(), 0.01, 1.0);
        var duration = builder.defineInRange("stagger_duration_ticks", DEFAULTS.staggerDurationTicks(), 11, NetworkLimits.MAX_TICKS);
        var immunity = builder.defineInRange("stagger_immunity_ticks", DEFAULTS.staggerImmunityTicks(), 1, NetworkLimits.MAX_TICKS);
        var rapidWindow = builder.defineInRange("stagger_rapid_window_ticks", DEFAULTS.staggerRapidWindowTicks(), 1, NetworkLimits.MAX_TICKS);
        var rapidFraction = builder.defineInRange("stagger_rapid_fraction", DEFAULTS.staggerRapidFraction(), 0.001, 0.999);
        var phase = builder.defineInRange("phase_health_ratio", DEFAULTS.phaseHealthRatio(), 0.01, 1.0);
        var damage = builder.defineInRange("damage_multiplier", DEFAULTS.damageMultiplier(), 0.0, 10.0);
        var magic = builder.defineInRange("magic_chance", DEFAULTS.magicChance(), 0.0, 1.0);
        var split = cooldown(builder, Move.SPLIT, DEFAULTS.splitCooldownTicks());
        var pulse = cooldown(builder, Move.PULSE, DEFAULTS.pulseCooldownTicks());
        var relay = cooldown(builder, Move.RELAY, DEFAULTS.relayCooldownTicks());
        var undertow = cooldown(builder, Move.UNDERTOW, DEFAULTS.undertowCooldownTicks());
        var fan = cooldown(builder, Move.FAN, DEFAULTS.fanCooldownTicks());
        var sweep = cooldown(builder, Move.SWEEP, DEFAULTS.sweepCooldownTicks());
        var glide = cooldown(builder, Move.GLIDE, DEFAULTS.glideCooldownTicks());
        var spit = cooldown(builder, Move.SPIT, DEFAULTS.spitCooldownTicks());
        var slam = cooldown(builder, Move.SLAM, DEFAULTS.slamCooldownTicks());
        var counter = cooldown(builder, Move.COUNTER, DEFAULTS.counterCooldownTicks());
        var hook = cooldown(builder, Move.HOOK, DEFAULTS.hookCooldownTicks());
        var breakout = cooldown(builder, Move.BREAKOUT, DEFAULTS.breakoutCooldownTicks());
        var whirl = cooldown(builder, Move.WHIRL, DEFAULTS.whirlCooldownTicks());
        var orbit = cooldown(builder, Move.ORBIT, DEFAULTS.orbitCooldownTicks());
        var rushThrow = cooldown(builder, Move.RUSH_THROW, DEFAULTS.rushThrowCooldownTicks());
        var stomp = cooldown(builder, Move.STOMP, DEFAULTS.stompCooldownTicks());
        var frost = builder.define("frost_enabled", DEFAULTS.frostEnabled());
        var threshold = builder.defineInRange("frost_threshold", DEFAULTS.frostThreshold(), 1, 10_000);
        var pulseFrost = builder.defineInRange("pulse_frost", DEFAULTS.pulseFrost(), 0, 10_000);
        var undertowFrost = builder.defineInRange("undertow_frost", DEFAULTS.undertowFrost(), 0, 10_000);
        var fanFrost = builder.defineInRange("fan_frost", DEFAULTS.fanFrost(), 0, 10_000);
        var delay = builder.defineInRange("frost_decay_delay_ticks", DEFAULTS.frostDecayDelayTicks(), 0, NetworkLimits.MAX_TICKS);
        var interval = builder.defineInRange("frost_decay_interval_ticks", DEFAULTS.frostDecayIntervalTicks(), 1, NetworkLimits.MAX_TICKS);
        var decay = builder.defineInRange("frost_decay_per_interval", DEFAULTS.frostDecayPerInterval(), 0, 10_000);
        var slow = builder.defineInRange("frost_slow_ticks", DEFAULTS.frostSlowTicks(), 1, NetworkLimits.MAX_TICKS);
        var protection = builder.defineInRange("frost_immunity_ticks", DEFAULTS.frostImmunityTicks(), 1, NetworkLimits.MAX_TICKS);
        builder.push("hitboxes");
        var dimensions = new EnumMap<MountedRanges.Key, Supplier<Double>>(MountedRanges.Key.class);
        for (var key : MountedRanges.Key.values()) {
            dimensions.put(key, builder.defineInRange(key.key(), key.defaultValue(), key.min(), key.max()));
        }
        builder.pop();
        builder.push("damage");
        var attacks = new EnumMap<MountedDamage, Supplier<DamageFormula>>(MountedDamage.class);
        for (var key : MountedDamage.values()) {
            builder.push(key.key());
            var flat = builder.defineInRange("flat", key.defaults().flat(), 0.0, 1_000_000.0);
            var ratio = builder.defineInRange("attack_ratio", key.defaults().attackRatio(), 0.0, 10.0);
            attacks.put(key, () -> new DamageFormula(flat.get(), ratio.get()));
            builder.pop();
        }
        builder.pop(2);
        return () -> new MountedTrialSettings(CreatureCombatMode.parse(mode.get()), weight.get(),
                grace.get(), unloadReset.get(), capacity.get(),
                duration.get(), immunity.get(), rapidWindow.get(), rapidFraction.get(),
                phase.get(), damage.get(), magic.get(), split.get(), pulse.get(),
                relay.get(), undertow.get(), fan.get(), sweep.get(), glide.get(), spit.get(), slam.get(),
                counter.get(), hook.get(), breakout.get(), whirl.get(), orbit.get(), rushThrow.get(), stomp.get(),
                frost.get(), threshold.get(), pulseFrost.get(), undertowFrost.get(), fanFrost.get(),
                delay.get(), interval.get(), decay.get(), slow.get(), protection.get(),
                MountedRanges.read(key -> dimensions.get(key).get()), formulas(key -> attacks.get(key).get()),
                extraHealth.get(), scaledPlayers.get(), multipliers(key -> resistances.get(key).get()));
    }
}
